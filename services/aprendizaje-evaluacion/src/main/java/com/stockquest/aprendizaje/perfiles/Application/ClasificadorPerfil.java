package com.stockquest.aprendizaje.perfiles.Application;

import java.util.Map;

public interface ClasificadorPerfil {
    String version();
    String sha256();
    Map<String,Double> clasificar(String userId,String simulationId,Map<String,Object> indicadores);
}
