package com.stockquest.aprendizaje.refuerzo.domain;

import com.stockquest.aprendizaje.domain.Fallo;
import com.stockquest.aprendizaje.perfiles.domain.IndicadoresPerfil;
import java.util.*;

public record ContextoSintetico(String fixtureId,String userId,String simulationId,boolean synthetic,Set<String> completedActivities) {
    public ContextoSintetico {
        IndicadoresPerfil.id(userId);IndicadoresPerfil.id(simulationId);
        if(!synthetic||fixtureId==null||!fixtureId.matches("synth-[a-zA-Z0-9_-]{1,80}"))throw Fallo.invalido("Se requiere un fixture synth-* declarado sintético.");
        if(completedActivities==null||completedActivities.size()>100||completedActivities.stream().anyMatch(Objects::isNull))throw Fallo.invalido("Progreso sintético inválido.");
        completedActivities=Set.copyOf(completedActivities);
    }
}
