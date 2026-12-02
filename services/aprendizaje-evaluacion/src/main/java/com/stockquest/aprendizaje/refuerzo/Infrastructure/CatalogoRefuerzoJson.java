package com.stockquest.aprendizaje.refuerzo.Infrastructure;

import com.fasterxml.jackson.databind.*;
import com.stockquest.aprendizaje.refuerzo.domain.CatalogoRefuerzo;
import com.stockquest.aprendizaje.perfiles.Application.AnalizarPerfil;
import com.stockquest.aprendizaje.perfiles.domain.IndicadoresPerfil;
import java.util.*;
import java.security.MessageDigest;

public final class CatalogoRefuerzoJson {
    private CatalogoRefuerzoJson() {}
    private static String texto(JsonNode node,String field) {
        var value=node.get(field);if(value==null||!value.isTextual()||value.asText().isBlank())throw new IllegalStateException("Campo inválido de catálogo: "+field);
        return value.asText();
    }
    private static List<String> lista(JsonNode value) {
        if(value==null||!value.isArray())throw new IllegalStateException("Lista inválida del catálogo");
        List<String> result=new ArrayList<>();for(var item:value){if(!item.isTextual())throw new IllegalStateException("Referencia inválida");result.add(item.asText());}return result;
    }
    public static CatalogoRefuerzo cargar(ObjectMapper mapper) {
        try(var stream=CatalogoRefuerzoJson.class.getResourceAsStream("/catalogs/catalogo-refuerzo-sintetico.v1.json")) {
            if(stream==null)throw new IllegalStateException("Catálogo no empaquetado");
            byte[] bytes=stream.readAllBytes();var json=mapper.readTree(bytes);
            if(json.path("schemaVersion").asInt()!=1||!json.path("syntheticOnly").asBoolean())throw new IllegalStateException("Solo se admite catálogo sintético v1");
            Map<String,CatalogoRefuerzo.Actividad> activities=new LinkedHashMap<>();
            for(var item:json.path("lessons")) {
                var q=item.path("reassessment");var question=new CatalogoRefuerzo.Pregunta(texto(q,"id"),texto(q,"question"),lista(q.get("options")));
                agregar(activities,new CatalogoRefuerzo.Actividad(texto(item,"id"),"microleccion",texto(item,"title"),texto(item,"objective"),
                    item.path("estimatedMinutes").path("total").asInt(),lista(item.path("prerequisites").get("previousLessonRefs")),
                    texto(item.path("source"),"pointer"),question,"Responder la variante; la corrección se realiza con la solución reservada. No acredita dominio general."));
            }
            for(var item:json.path("scenarios")) {
                var prerequisites=new ArrayList<>(lista(item.path("prerequisites").get("lessonRefs")));
                var previous=item.path("prerequisites").get("previousScenarioRef");if(previous!=null&&!previous.isNull())prerequisites.add(previous.asText());
                agregar(activities,new CatalogoRefuerzo.Actividad(texto(item,"id"),"simulacion",texto(item,"title"),texto(item,"objective"),
                    item.path("estimatedMinutes").asInt(),prerequisites,texto(item.path("source"),"pointer"),null,
                    "Finalizar todos los días y registrar el resultado sintético. Comparar solo condiciones equivalentes; completar no demuestra mejora."));
            }
            List<CatalogoRefuerzo.Regla> rules=new ArrayList<>();
            for(var item:json.path("selectionRules")) {
                var condition=item.path("when");String field=texto(condition,"field"),operator=texto(condition,"operator");
                if(!IndicadoresPerfil.CAMPOS.contains(field)||!Set.of("lt","gt").contains(operator)||!condition.path("value").isNumber())throw new IllegalStateException("Condición no compatible");
                if(!new HashSet<>(lista(item.get("profiles"))).equals(new HashSet<>(AnalizarPerfil.CLASES)))throw new IllegalStateException("Filtro de perfiles no compatible");
                rules.add(new CatalogoRefuerzo.Regla(texto(item,"id"),item.path("priority").asInt(),field,operator,condition.path("value").asDouble(),lista(item.get("lessonRefs")),texto(item,"rationale")));
            }
            Map<String,CatalogoRefuerzo.Plantilla> templates=new HashMap<>();
            for(var item:json.path("profileTemplates")) {
                var template=new CatalogoRefuerzo.Plantilla(texto(item,"profile"),texto(item,"goal"),lista(item.get("defaultLessonRefs")),texto(item,"scenarioRef"),lista(item.get("method")));
                if(templates.putIfAbsent(template.profile(),template)!=null)throw new IllegalStateException("Plantilla repetida");
            }
            if(!templates.keySet().equals(new HashSet<>(AnalizarPerfil.CLASES))||activities.size()!=11)throw new IllegalStateException("Inventario incompatible");
            for(var activity:activities.values())for(String id:activity.prerequisites())referencia(activities,id,null);
            for(var rule:rules)for(String id:rule.lessonRefs())referencia(activities,id,"microleccion");
            for(var template:templates.values()){for(String id:template.lessonRefs())referencia(activities,id,"microleccion");referencia(activities,template.scenarioRef(),"simulacion");}
            var policy=json.path("selectionPolicy");int maxLessons=policy.path("maxMicroLessons").asInt(),maxScenarios=policy.path("maxScenarios").asInt();
            if(maxLessons<1||maxLessons>9||maxScenarios!=1)throw new IllegalStateException("Límites de catálogo incompatibles");
            return new CatalogoRefuerzo(texto(json,"version"),HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),maxLessons,maxScenarios,activities,rules,templates);
        }catch(Exception e){throw new IllegalStateException("No fue posible cargar el catálogo de refuerzo",e);}
    }
    private static void agregar(Map<String,CatalogoRefuerzo.Actividad> map,CatalogoRefuerzo.Actividad a) {
        if(a.estimatedMinutes()<1||map.putIfAbsent(a.id(),a)!=null)throw new IllegalStateException("Actividad inválida o repetida");
    }
    private static void referencia(Map<String,CatalogoRefuerzo.Actividad> map,String id,String type) {
        if(!map.containsKey(id)||(type!=null&&!type.equals(map.get(id).type())))throw new IllegalStateException("Referencia inválida: "+id);
    }
}
