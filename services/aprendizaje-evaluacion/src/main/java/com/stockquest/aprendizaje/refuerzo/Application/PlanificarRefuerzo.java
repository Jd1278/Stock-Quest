package com.stockquest.aprendizaje.refuerzo.Application;

import com.stockquest.aprendizaje.Application.UnidadDeTrabajo;
import com.stockquest.aprendizaje.domain.Fallo;
import com.stockquest.aprendizaje.perfiles.Application.InformesPerfil;
import com.stockquest.aprendizaje.perfiles.domain.*;
import com.stockquest.aprendizaje.refuerzo.domain.*;
import java.time.Clock;
import java.util.*;

public final class PlanificarRefuerzo {
    private final CatalogoRefuerzo catalogo;private final PlanesRefuerzo planes;private final InformesPerfil informes;
    private final UnidadDeTrabajo tx;private final Clock clock;private final String modelVersion;
    public PlanificarRefuerzo(CatalogoRefuerzo c,PlanesRefuerzo p,InformesPerfil i,UnidadDeTrabajo tx,Clock clock,String modelVersion) {
        this.catalogo=c;this.planes=p;this.informes=i;this.tx=tx;this.clock=clock;this.modelVersion=modelVersion;
    }
    public PlanRefuerzo registrar(ContextoSintetico contexto) {
        if(!catalogo.activities().keySet().containsAll(contexto.completedActivities()))throw Fallo.invalido("Actividad de progreso desconocida.");
        return tx.ejecutar(()->{
            planes.bloquearSesion(contexto.simulationId());
            var informe=planes.informe(contexto.userId(),contexto.simulationId(),modelVersion)
                .orElseThrow(()->new Fallo(Fallo.Tipo.NO_ENCONTRADO,"No existe informe del primer agente para esa sesión y usuario."));
            planes.registrarContexto(contexto);
            return generar(informe,contexto);
        });
    }
    public PlanRefuerzo consultar(String usuario,String sesion) {
        IndicadoresPerfil.id(usuario);IndicadoresPerfil.id(sesion);
        return tx.ejecutar(()->{
            planes.bloquearSesion(sesion);
            var informe=planes.informe(usuario,sesion,modelVersion).orElseThrow(()->noEncontrado());
            var contexto=planes.contextoActual(sesion).filter(c->c.userId().equals(usuario)).orElseThrow(()->noEncontrado());
            return planes.buscar(informe.id(),informe.revision(),catalogo.version(),contexto.fixtureId()).orElseThrow(()->noEncontrado());
        });
    }
    private Fallo noEncontrado(){return new Fallo(Fallo.Tipo.NO_ENCONTRADO,"Plan de la revisión actual no disponible todavía.");}
    /** Consume un lote y confirma cursor/planes juntos. Registrar contexto recupera informes anteriores omitidos. */
    public int procesarPendientes(int limite) {
        if(limite<1||limite>100)throw Fallo.invalido("Límite de consumo inválido.");
        return tx.ejecutar(()->{
            long cursor=planes.bloquearCursor();var eventos=informes.eventos(cursor,limite);
            for(var evento:eventos) {
                var informe=evento.report();
                if("InformePerfilGenerado".equals(evento.type())&&modelVersion.equals(informe.modelVersion())) {
                    planes.bloquearSesion(informe.simulationId());
                    planes.contextoActual(informe.simulationId()).filter(c->c.userId().equals(informe.userId())).ifPresent(c->generar(informe,c));
                }
                planes.avanzarCursor(evento.cursor());
            }
            return eventos.size();
        });
    }
    private PlanRefuerzo generar(InformePerfil informe,ContextoSintetico contexto) {
        var previo=planes.buscar(informe.id(),informe.revision(),catalogo.version(),contexto.fixtureId());
        if(previo.isPresent()) {
            if(!previo.get().catalogSha256().equals(catalogo.sha256()))throw new IllegalStateException("Catálogo modificado sin incrementar versión.");
            return previo.get();
        }
        boolean insuficiente="DATOS_INSUFICIENTES".equals(informe.status())||!informe.missingIndicators().isEmpty();
        var actividades=new ArrayList<CatalogoRefuerzo.Actividad>();var reglas=new ArrayList<String>();
        var diferidas=new ArrayList<String>();var faltantes=new LinkedHashSet<String>();List<String> metodo=List.of();
        String objetivo="Esperar indicadores completos del primer agente.",estado="PENDIENTE_INFORMACION";
        if(!insuficiente) {
            var plantilla=catalogo.templates().get(informe.profile());
            if(!"CLASIFICADO".equals(informe.status())||plantilla==null)throw Fallo.invalido("Informe no compatible con el catálogo.");
            var candidatos=new LinkedHashSet<String>();
            for(var regla:catalogo.rules().stream().sorted(Comparator.comparingInt(CatalogoRefuerzo.Regla::priority).reversed()).toList()) {
                Object valor=informe.indicators().get(regla.field());
                if(valor instanceof Number n&&Double.isFinite(n.doubleValue())) {
                    boolean coincide=switch(regla.operator()){case "lt"->n.doubleValue()<regla.value();case "gt"->n.doubleValue()>regla.value();default->throw new IllegalStateException("Operador desconocido");};
                    if(coincide){reglas.add(regla.id());candidatos.addAll(regla.lessonRefs());}
                }
            }
            candidatos.addAll(plantilla.lessonRefs());
            int seleccionadas=0;for(String id:candidatos) {
                if(seleccionadas++<catalogo.maxLessons())actividades.add(catalogo.activities().get(id));else diferidas.add(id);
            }
            if(catalogo.maxScenarios()>0)actividades.add(catalogo.activities().get(plantilla.scenarioRef()));
            for(var actividad:actividades)for(String requisito:actividad.prerequisites())if(!contexto.completedActivities().contains(requisito))faltantes.add(requisito);
            estado=faltantes.isEmpty()?"PROPUESTA_PEDAGOGICA_SINTETICA":"PENDIENTE_PRERREQUISITOS";
            objetivo=plantilla.goal();metodo=plantilla.method();
        }
        var plan=new PlanRefuerzo(UUID.randomUUID().toString(),informe.userId(),informe.simulationId(),informe.id(),informe.revision(),
            informe.modelVersion(),catalogo.version(),catalogo.sha256(),contexto.fixtureId(),true,clock.instant(),estado,
            insuficiente?null:informe.profile(),objetivo,actividades,metodo,reglas,diferidas,new ArrayList<>(faltantes),contexto.completedActivities(),
            actividades.stream().mapToInt(CatalogoRefuerzo.Actividad::estimatedMinutes).sum(),
            "Registrar respuestas y seguimiento sintéticos por separado. No cambiar el perfil ni fabricar una mejora; los tiempos excluyen prerrequisitos y repeticiones.",
            "Procedencia sintética declarada por productor interno autenticado; fixture "+contexto.fixtureId());
        planes.guardar(plan);return plan;
    }
}
