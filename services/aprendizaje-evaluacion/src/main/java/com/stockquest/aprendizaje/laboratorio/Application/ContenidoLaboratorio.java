package com.stockquest.aprendizaje.laboratorio.Application;
import com.stockquest.aprendizaje.laboratorio.domain.DatosLaboratorio.*;
import java.util.Map;
public interface ContenidoLaboratorio {
    Map<String,Object> indicadores(String seed);
    String texto(String activityId);
    Resultado corregir(String activityId,int answer);
    Escenario escenario(String activityId);
}
