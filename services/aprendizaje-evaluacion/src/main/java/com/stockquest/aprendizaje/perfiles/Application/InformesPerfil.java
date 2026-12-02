package com.stockquest.aprendizaje.perfiles.Application;

import com.stockquest.aprendizaje.perfiles.domain.InformePerfil;
import java.util.*;

public interface InformesPerfil {
    void bloquear(String simulationId);
    boolean sesionPertenece(String simulationId,String userId);
    Optional<InformePerfil> buscar(String simulationId,String modelVersion);
    void guardarYPublicar(InformePerfil informe);
    List<EventoInforme> eventos(long after,int limit);
    record EventoInforme(long cursor,String type,InformePerfil report) {}
}
