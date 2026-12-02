package com.stockquest.aprendizaje.refuerzo.domain;

import java.util.*;

public record CatalogoRefuerzo(String version,String sha256,int maxLessons,int maxScenarios,
        Map<String,Actividad> activities,List<Regla> rules,Map<String,Plantilla> templates) {
    public CatalogoRefuerzo {activities=Collections.unmodifiableMap(new LinkedHashMap<>(activities));rules=List.copyOf(rules);templates=Map.copyOf(templates);}
    public record Pregunta(String id,String question,List<String> options) {public Pregunta{options=List.copyOf(options);}}
    // Deliberadamente no incluye correctIndex ni explanation del evaluador.
    public record Actividad(String id,String type,String title,String objective,int estimatedMinutes,
            List<String> prerequisites,String sourcePointer,Pregunta reassessment,String completionCriterion) {
        public Actividad{prerequisites=List.copyOf(prerequisites);}
    }
    public record Regla(String id,int priority,String field,String operator,double value,List<String> lessonRefs,String rationale) {
        public Regla{lessonRefs=List.copyOf(lessonRefs);}
    }
    public record Plantilla(String profile,String goal,List<String> lessonRefs,String scenarioRef,List<String> method) {
        public Plantilla{lessonRefs=List.copyOf(lessonRefs);method=List.copyOf(method);}
    }
}
