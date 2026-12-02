package com.stockquest.aprendizaje.laboratorio.Application;
import com.stockquest.aprendizaje.laboratorio.domain.DatosLaboratorio.*;
import java.util.*;
public interface RepositorioLaboratorio {
    void bloquear(String key);
    Optional<Sesion> buscar(String owner,String id);
    Optional<Sesion> solicitud(String owner,UUID requestId);
    List<Sesion> listar(String owner);
    void crear(Sesion session);
    List<Accion> historial(String sessionId);
    void guardar(String sessionId,Accion action);
}
