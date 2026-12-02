package com.stockquest.aprendizaje.perfiles.Application;

import com.stockquest.aprendizaje.Application.UnidadDeTrabajo;
import com.stockquest.aprendizaje.domain.Fallo;
import com.stockquest.aprendizaje.perfiles.domain.*;
import java.time.Clock;
import java.util.*;

public final class AnalizarPerfil {
    public static final List<String> CLASES=List.of("Apto","Bloqueo_Cognitivo","Exceso_Confianza");
    private final ClasificadorPerfil modelo; private final InformesPerfil informes; private final UnidadDeTrabajo tx; private final Clock clock;
    public AnalizarPerfil(ClasificadorPerfil modelo,InformesPerfil informes,UnidadDeTrabajo tx,Clock clock) {
        this.modelo=modelo;this.informes=informes;this.tx=tx;this.clock=clock;
    }
    public InformePerfil ejecutar(String usuario,String sesion,Map<String,Object> datos,String fuente) {
        IndicadoresPerfil.id(usuario);IndicadoresPerfil.id(sesion);
        var indicadores=IndicadoresPerfil.validar(datos);
        return tx.ejecutar(()->{
            informes.bloquear(sesion);
            if(!informes.sesionPertenece(sesion,usuario))throw new Fallo(Fallo.Tipo.NO_ENCONTRADO,"No existe una sesión finalizada para el aprendiz.");
            var previo=informes.buscar(sesion,modelo.version());
            if(previo.isPresent()) {
                var anterior=previo.get();
                if(!anterior.userId().equals(usuario))throw new Fallo(Fallo.Tipo.CONFLICTO,"La sesión pertenece a otro aprendiz.");
                var originales=IndicadoresPerfil.validar(anterior.indicators());
                if(originales.equals(indicadores)||indicadores.isEmpty())return anterior;
                if("CLASIFICADO".equals(anterior.status())||!indicadores.entrySet().containsAll(originales.entrySet()))
                    throw new Fallo(Fallo.Tipo.CONFLICTO,"Los indicadores previamente registrados no pueden modificarse.");
            }
            var faltantes=IndicadoresPerfil.faltantes(indicadores);
            Map<String,Double> scores=faltantes.isEmpty()?modelo.clasificar(usuario,sesion,indicadores):Map.of();
            String perfil=null;
            if(faltantes.isEmpty()) {
                if(!scores.keySet().equals(new HashSet<>(CLASES))||scores.values().stream().anyMatch(v->v==null||!Double.isFinite(v)||v<0||v>1)
                        ||Math.abs(scores.values().stream().mapToDouble(Double::doubleValue).sum()-1)>1e-9)
                    throw new IllegalStateException("Salida inválida del clasificador.");
                perfil=CLASES.getFirst();for(String clase:CLASES)if(scores.get(clase)>scores.get(perfil))perfil=clase;
            }
            var informe=new InformePerfil(previo.map(InformePerfil::id).orElseGet(()->UUID.randomUUID().toString()),usuario,sesion,
                modelo.version(),modelo.sha256(),previo.map(i->i.revision()+1).orElse(1),clock.instant(),faltantes.isEmpty()?"CLASIFICADO":"DATOS_INSUFICIENTES",
                perfil,scores,indicadores,faltantes,fuente,true,faltantes.isEmpty()?
                "Perfil estimado para esta sesión por J48. Indicadores adjuntos son observaciones, no una explicación causal. Modelo validado con datos sintéticos; puntuaciones no calibradas. Requiere revisión docente.":
                "No se asigna un perfil: faltan indicadores del contrato del modelo. No se sustituyen por puntaje, beneficio o nivel de servicio.");
            informes.guardarYPublicar(informe);return informe;
        });
    }
    public InformePerfil consultar(String usuario,String sesion) {
        IndicadoresPerfil.id(usuario);IndicadoresPerfil.id(sesion);
        return informes.buscar(sesion,modelo.version()).filter(i->i.userId().equals(usuario))
            .orElseThrow(()->new Fallo(Fallo.Tipo.NO_ENCONTRADO,"Informe no encontrado."));
    }
}
