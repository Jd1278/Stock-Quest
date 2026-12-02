package com.stockquest.aprendizaje.perfiles.domain;

import com.stockquest.aprendizaje.domain.Fallo;
import java.util.*;

/** Contrato v1 del simulador de entrenamiento; no equivale a una rúbrica clínica. */
public final class IndicadoresPerfil {
    private IndicadoresPerfil() {}
    public static final List<String> CAMPOS = List.of("nivel_experiencia_previa","horas_capacitacion_teorica",
        "modulos_completados","puntaje_evaluacion_teorica","intentos_quiz","tiempo_lectura_contenido_seg",
        "tasa_acierto_conceptual","tiempo_decision_critica_seg","variacion_stock_seguridad_pct",
        "frecuencia_consulta_pistas","cambios_orden_antes_confirmar","costo_operativo_resultante",
        "quiebres_stock_generados","sobrecosto_almacenamiento","nivel_riesgo_asumido");
    private static final double[] MIN = {0,0,0,0,1,60,0,3,-80,0,0,0,0,0,0};
    private static final double[] MAX = {0,Double.MAX_VALUE,9,100,8,2400,1,1200,180,25,25,Double.MAX_VALUE,14,Double.MAX_VALUE,0};
    private static final Set<Integer> ENTEROS = Set.of(2,4,9,10,12);
    public static Map<String,Object> validar(Map<String,Object> entrada) {
        if(entrada==null) throw Fallo.invalido("Se requiere el objeto indicadores.");
        if(!CAMPOS.containsAll(entrada.keySet())) throw Fallo.invalido("Indicador desconocido.");
        Map<String,Object> valores = new TreeMap<>();
        for(int i=0;i<CAMPOS.size();i++) {
            String campo=CAMPOS.get(i); Object valor=entrada.get(campo);
            if(valor==null) continue;
            if(i==0||i==14) {
                Set<String> permitidos=i==0?Set.of("Principiante","Intermedio","Avanzado"):Set.of("Bajo","Medio","Alto");
                if(!(valor instanceof String s)||!permitidos.contains(s)) throw Fallo.invalido("Categoría inválida: "+campo);
                valores.put(campo,valor);
            } else {
                if(!(valor instanceof Number n)) throw Fallo.invalido("Se requiere un número: "+campo);
                double v=n.doubleValue();
                if(!Double.isFinite(v)||v<MIN[i]||v>MAX[i]||(ENTEROS.contains(i)&&v!=Math.rint(v)))
                    throw Fallo.invalido("Indicador fuera del contrato del modelo: "+campo);
                valores.put(campo,v);
            }
        }
        return Collections.unmodifiableMap(valores);
    }
    public static List<String> faltantes(Map<String,Object> valores) {return CAMPOS.stream().filter(c->!valores.containsKey(c)).toList();}
    public static void id(String valor) {if(valor==null||valor.isBlank()||valor.length()>100)throw Fallo.invalido("Identificador inválido.");}
}
