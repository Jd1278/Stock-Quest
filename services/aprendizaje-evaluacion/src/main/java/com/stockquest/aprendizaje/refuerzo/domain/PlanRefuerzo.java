package com.stockquest.aprendizaje.refuerzo.domain;

import java.time.Instant;
import java.util.*;

public record PlanRefuerzo(String id,String userId,String simulationId,String reportId,int reportRevision,
        String modelVersion,String catalogVersion,String catalogSha256,String fixtureId,boolean synthetic,
        Instant generatedAt,String status,String profile,String goal,List<CatalogoRefuerzo.Actividad> activities,
        List<String> method,List<String> matchedRules,List<String> deferredActivities,List<String> missingPrerequisites,
        Set<String> completedActivities,int estimatedMinutes,String reassessmentPolicy,String provenance) {
    public PlanRefuerzo {activities=List.copyOf(activities);method=List.copyOf(method);matchedRules=List.copyOf(matchedRules);
        deferredActivities=List.copyOf(deferredActivities);missingPrerequisites=List.copyOf(missingPrerequisites);completedActivities=Set.copyOf(completedActivities);}
}
