package com.stockquest.aprendizaje;

import com.stockquest.aprendizaje.Application.UnidadDeTrabajo;
import com.stockquest.aprendizaje.domain.Fallo;
import com.stockquest.aprendizaje.perfiles.Application.*;
import com.stockquest.aprendizaje.perfiles.domain.*;
import com.stockquest.aprendizaje.perfiles.Infrastructure.ClasificadorPerfilWeka;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AgentePerfilTest {
    static Map<String,Object> indicadores() {
        Map<String,Object> result=new LinkedHashMap<>();
        Object[] values={"Avanzado",12.4,6,75,3,816,0.5,722.65,-53.12,7,8,7643.6,3,21.2,"Bajo"};
        for(int i=0;i<values.length;i++)result.put(IndicadoresPerfil.CAMPOS.get(i),values[i]);return result;
    }
    static class Memoria implements InformesPerfil {
        InformePerfil actual;int publicaciones;boolean pertenece=true;
        public void bloquear(String s){}
        public boolean sesionPertenece(String s,String u){return pertenece;}
        public Optional<InformePerfil> buscar(String s,String v){return Optional.ofNullable(actual);}
        public void guardarYPublicar(InformePerfil i){actual=i;publicaciones++;}
        public List<EventoInforme> eventos(long a,int l){return List.of();}
    }
    static AnalizarPerfil agente(ClasificadorPerfil modelo,InformesPerfil informes) {
        return new AnalizarPerfil(modelo,informes,new UnidadDeTrabajo(){public <T>T ejecutar(Supplier<T> s){return s.get();}},Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"),ZoneOffset.UTC));
    }
    ClasificadorPerfil simulado() {
        var modelo=mock(ClasificadorPerfil.class);when(modelo.version()).thenReturn("v1");when(modelo.sha256()).thenReturn("hash");
        when(modelo.clasificar(anyString(),anyString(),anyMap())).thenReturn(Map.of("Apto",0.1,"Bloqueo_Cognitivo",0.8,"Exceso_Confianza",0.1));return modelo;
    }
    @Test void incompletoNoClasificaNiInventaValoresYReintentoNoDuplica() {
        var modelo=simulado();var repo=new Memoria();var agente=agente(modelo,repo);
        var a=agente.ejecutar("u","s",Map.of(),"evento");var b=agente.ejecutar("u","s",Map.of(),"evento");
        assertEquals("DATOS_INSUFICIENTES",a.status());assertNull(a.profile());assertEquals(15,a.missingIndicators().size());
        assertTrue(a.scores().isEmpty());assertEquals(a,b);assertEquals(1,repo.publicaciones);verify(modelo,never()).clasificar(any(),any(),any());
    }
    @Test void completarDatosPublicaUnaRevisionYProtegeResultadosAnteriores() {
        var repo=new Memoria();var agente=agente(simulado(),repo);var inicial=agente.ejecutar("u","s",Map.of(),"evento");
        var informe=agente.ejecutar("u","s",indicadores(),"interno");
        assertEquals(inicial.id(),informe.id());assertEquals(2,informe.revision());assertEquals("Bloqueo_Cognitivo",informe.profile());
        assertTrue(informe.requiresTeacherReview());assertEquals(2,repo.publicaciones);
        assertEquals(informe,agente.ejecutar("u","s",indicadores(),"interno"));
        assertEquals(informe,agente.ejecutar("u","s",Map.of(),"evento"));
        var distintos=indicadores();distintos.put("intentos_quiz",4);
        assertEquals(Fallo.Tipo.CONFLICTO,assertThrows(Fallo.class,()->agente.ejecutar("u","s",distintos,"interno")).tipo());
        assertEquals(2,repo.publicaciones);
    }
    @Test void noAnalizaSesionesAjenasNiExponeInformeDeOtroAprendiz() {
        var repo=new Memoria();repo.pertenece=false;var agente=agente(simulado(),repo);
        assertEquals(Fallo.Tipo.NO_ENCONTRADO,assertThrows(Fallo.class,()->agente.ejecutar("u","s",Map.of(),"evento")).tipo());
        repo.pertenece=true;agente.ejecutar("u","s",Map.of(),"evento");
        assertThrows(Fallo.class,()->agente.consultar("otro","s"));
    }
    @Test void rechazaDatosFueraDelContrato() {
        for(Object invalido:List.of("75",Double.NaN,Double.POSITIVE_INFINITY,-1,150)) {
            var datos=indicadores();datos.put("puntaje_evaluacion_teorica",invalido);assertThrows(Fallo.class,()->IndicadoresPerfil.validar(datos));
        }
        var datos=indicadores();datos.put("intentos_quiz",1.5);assertThrows(Fallo.class,()->IndicadoresPerfil.validar(datos));
        assertThrows(Fallo.class,()->IndicadoresPerfil.validar(Map.of("score",99)));
    }
    @Test void adapterWekaCoincideConFixtureIndependienteYNoUsaIdsComoPredictores() throws Exception {
        // Distribuciones exportadas en fase 1, seleccionadas sin modificar las entradas válidas.
        var modelo=new ClasificadorPerfilWeka();
        try(var stream=getClass().getResourceAsStream("/perfiles/casos.csv")) {
            assertNotNull(stream);
            var lines=new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).strip().split("\\R");
            for(String line:lines) {
                var values=line.split(",");Map<String,Object> datos=new LinkedHashMap<>();
                for(int i=0;i<15;i++)datos.put(IndicadoresPerfil.CAMPOS.get(i),i==0||i==14?values[i]:Double.valueOf(values[i]));
                var resultado=modelo.clasificar("usuario","sesion",datos);
                for(int i=0;i<3;i++)assertEquals(Double.parseDouble(values[15+i]),resultado.get(AnalizarPerfil.CLASES.get(i)),1e-12);
                assertEquals(resultado,modelo.clasificar("otro-usuario","otra-sesion",datos));
            }
        }
    }
}
