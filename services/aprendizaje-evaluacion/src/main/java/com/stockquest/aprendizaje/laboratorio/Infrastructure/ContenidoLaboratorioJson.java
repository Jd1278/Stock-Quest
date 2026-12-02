package com.stockquest.aprendizaje.laboratorio.Infrastructure;
import com.fasterxml.jackson.databind.*;
import com.stockquest.aprendizaje.laboratorio.Application.ContenidoLaboratorio;
import com.stockquest.aprendizaje.laboratorio.domain.DatosLaboratorio.*;
import com.stockquest.aprendizaje.perfiles.domain.IndicadoresPerfil;
import com.stockquest.aprendizaje.domain.Fallo;
import java.util.*;
public final class ContenidoLaboratorioJson implements ContenidoLaboratorio {
    private final JsonNode catalog,source;private final ObjectMapper mapper;
    public ContenidoLaboratorioJson(ObjectMapper mapper){this.mapper=mapper;
        try(var c=getClass().getResourceAsStream("/catalogs/catalogo-refuerzo-sintetico.v1.json");var s=getClass().getResourceAsStream("/catalogs/stockquest.json")){
            catalog=mapper.readTree(c);source=mapper.readTree(s);
        }catch(Exception e){throw new IllegalStateException("Contenido del laboratorio no disponible",e);}
    }
    public Map<String,Object> indicadores(String seed){
        Object[] v=switch(seed){
            case "Apto"->new Object[]{"Principiante",11.45,5,80,3,835,0.75,43.49,4.59,1,0,6964.8,0,18.4,"Medio"};
            case "Bloqueo_Cognitivo"->new Object[]{"Principiante",5.59,2,55,3,817,0.45,415.27,-27.13,9,6,6820.2,0,27.2,"Medio"};
            case "Exceso_Confianza"->new Object[]{"Principiante",13.49,6,75,2,842,0.5,11.78,-14.38,0,0,7046.6,1,16,"Alto"};
            default->throw Fallo.invalido("Fixture desconocido.");};
        Map<String,Object> result=new LinkedHashMap<>();for(int i=0;i<v.length;i++)result.put(IndicadoresPerfil.CAMPOS.get(i),v[i]);return result;
    }
    private JsonNode encontrar(String type,String id){for(var a:catalog.path(type))if(a.path("id").asText().equals(id))return a;throw Fallo.invalido("Actividad desconocida.");}
    public String texto(String id){var a=encontrar("lessons",id);return source.at(a.path("source").path("pointer").asText()).path("body").asText();}
    public Resultado corregir(String id,int answer){var q=encontrar("lessons",id).path("reassessment");
        if(answer<0||answer>=q.path("options").size())throw Fallo.invalido("Opción inválida.");boolean correct=answer==q.path("correctIndex").asInt();
        return new Resultado(correct,correct,q.path("explanation").asText(),answer,null);
    }
    public Escenario escenario(String id){try{com.fasterxml.jackson.databind.node.ObjectNode node=source.at(encontrar("scenarios",id).path("source").path("pointer").asText()).deepCopy();return mapper.treeToValue(node.retain("initialStock","demand","leadTime","unitCost","salePrice","holdingCost","shortageCost","orderCost","maxOrder"),Escenario.class);}catch(Exception e){throw new IllegalStateException("Escenario inválido",e);}}
}
