package com.stockquest.aprendizaje.refuerzo.Application;

import com.stockquest.aprendizaje.perfiles.domain.InformePerfil;
import com.stockquest.aprendizaje.refuerzo.domain.*;
import java.util.Optional;

public interface PlanesRefuerzo {
    void bloquearSesion(String simulationId);
    Optional<InformePerfil> informe(String userId,String simulationId,String modelVersion);
    void registrarContexto(ContextoSintetico contexto);
    Optional<ContextoSintetico> contextoActual(String simulationId);
    Optional<PlanRefuerzo> buscar(String reportId,int revision,String catalogVersion,String fixtureId);
    void guardar(PlanRefuerzo plan);
    long bloquearCursor();
    void avanzarCursor(long cursor);
}
