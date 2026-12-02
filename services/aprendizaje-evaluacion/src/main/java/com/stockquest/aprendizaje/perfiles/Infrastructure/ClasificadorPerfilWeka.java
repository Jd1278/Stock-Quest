package com.stockquest.aprendizaje.perfiles.Infrastructure;

import com.stockquest.aprendizaje.perfiles.Application.ClasificadorPerfil;
import com.stockquest.aprendizaje.perfiles.Application.AnalizarPerfil;
import com.stockquest.aprendizaje.perfiles.domain.IndicadoresPerfil;
import weka.classifiers.Classifier;
import weka.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Solo deserializa el artefacto empaquetado cuyo hash se conoce. Weka no es thread-safe. */
public final class ClasificadorPerfilWeka implements ClasificadorPerfil {
    private static final String HASH="5f6571cb218a405e6b3ce4ea0ee634fbd2de043fd115c6723bbf96cf6e755a82";
    private final Classifier model; private final Instances header;
    public ClasificadorPerfilWeka() {
        try {
            byte[] bytes=resource("perfil_aprendiz.model");
            if(!HASH.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))))throw new IllegalStateException("Hash de modelo inesperado.");
            model=(Classifier)SerializationHelper.read(new ByteArrayInputStream(bytes));
            header=new Instances(new StringReader(new String(resource("cabecera.arff"),StandardCharsets.UTF_8)));
            header.setClassIndex(header.numAttributes()-1);
            if(header.numAttributes()!=18||header.classAttribute().numValues()!=3)throw new IllegalStateException("Cabecera incompatible.");
            for(int i=0;i<3;i++)if(!AnalizarPerfil.CLASES.get(i).equals(header.classAttribute().value(i)))throw new IllegalStateException("Clases incompatibles.");
            for(String campo:IndicadoresPerfil.CAMPOS)if(header.attribute(campo)==null)throw new IllegalStateException("Falta atributo "+campo);
        }catch(Exception e){throw new IllegalStateException("No fue posible cargar el modelo de perfiles.",e);}
    }
    private static byte[] resource(String name)throws IOException {
        try(var stream=ClasificadorPerfilWeka.class.getResourceAsStream("/models/perfil-v1/"+name)) {
            if(stream==null)throw new FileNotFoundException(name);return stream.readAllBytes();
        }
    }
    @Override public String version(){return "j48-perfil-sintetico-20261130-v1";}
    @Override public String sha256(){return HASH;}
    @Override public synchronized Map<String,Double> clasificar(String userId,String simulationId,Map<String,Object> datos) {
        var validos=IndicadoresPerfil.validar(datos);
        if(!IndicadoresPerfil.faltantes(validos).isEmpty())throw new IllegalArgumentException("Se requieren todos los indicadores.");
        try {
            // Estructura nueva por petición: evita acumular IDs string en la cabecera compartida.
            Instances input=header.stringFreeStructure();
            double[] values=new double[input.numAttributes()];Arrays.fill(values,Utils.missingValue());
            Instance row=new DenseInstance(1,values);row.setDataset(input);
            row.setValue(input.attribute("user_id"),userId);row.setValue(input.attribute("simulacion_id"),simulationId);
            for(var entry:validos.entrySet()) {
                var attr=input.attribute(entry.getKey());
                if(entry.getValue() instanceof Number n)row.setValue(attr,n.doubleValue());else row.setValue(attr,(String)entry.getValue());
            }
            row.setClassMissing();double[] distribution=model.distributionForInstance(row);
            Map<String,Double> result=new LinkedHashMap<>();
            for(int i=0;i<distribution.length;i++)result.put(input.classAttribute().value(i),distribution[i]);return result;
        }catch(Exception e){throw new IllegalStateException("No fue posible clasificar la sesión.",e);}
    }
}
