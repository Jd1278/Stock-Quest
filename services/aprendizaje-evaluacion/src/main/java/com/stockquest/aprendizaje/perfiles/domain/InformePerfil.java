package com.stockquest.aprendizaje.perfiles.domain;

import java.time.Instant;
import java.util.*;

public record InformePerfil(String id, String userId, String simulationId, String modelVersion, String modelSha256,
        int revision, Instant generatedAt, String status, String profile, Map<String,Double> scores,
        Map<String,Object> indicators, List<String> missingIndicators, String source, boolean requiresTeacherReview,
        String explanation) {
    public InformePerfil {scores=Map.copyOf(scores);indicators=Map.copyOf(indicators);missingIndicators=List.copyOf(missingIndicators);}
}
