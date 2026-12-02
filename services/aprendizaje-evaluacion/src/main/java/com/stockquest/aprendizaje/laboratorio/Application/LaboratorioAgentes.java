package com.stockquest.aprendizaje.laboratorio.Application;

import com.stockquest.aprendizaje.Application.UnidadDeTrabajo;
import com.stockquest.aprendizaje.domain.*;
import com.stockquest.aprendizaje.perfiles.Application.AnalizarPerfil;
import com.stockquest.aprendizaje.perfiles.domain.IndicadoresPerfil;
import com.stockquest.aprendizaje.refuerzo.Application.PlanificarRefuerzo;
import com.stockquest.aprendizaje.refuerzo.domain.*;
import com.stockquest.aprendizaje.laboratorio.domain.DatosLaboratorio;
import com.stockquest.aprendizaje.laboratorio.domain.DatosLaboratorio.*;
import java.time.Clock;
import java.util.*;

public final class LaboratorioAgentes {
    private final RepositorioLaboratorio repo;private final ContenidoLaboratorio contenido;private final CatalogoRefuerzo catalogo;
    private final AnalizarPerfil analista;private final PlanificarRefuerzo planificador;private final UnidadDeTrabajo tx;private final Clock clock;
    public LaboratorioAgentes(RepositorioLaboratorio r,ContenidoLaboratorio c,CatalogoRefuerzo cat,AnalizarPerfil a,PlanificarRefuerzo p,UnidadDeTrabajo tx,Clock clock){repo=r;contenido=c;catalogo=cat;analista=a;planificador=p;this.tx=tx;this.clock=clock;}
    private void autorizar(UsuarioAutenticado user){user.exigirGestor();}
    private Sesion sesion(String owner,String id){return repo.buscar(owner,id).orElseThrow(()->new Fallo(Fallo.Tipo.NO_ENCONTRADO,"Sesión sintética no encontrada."));}
    public Vista crear(UsuarioAutenticado user,String seed,UUID requestId){autorizar(user);return crear(user,seed,null,contenido.indicadores(seed),requestId);}
    private Vista crear(UsuarioAutenticado user,String seed,String parentId,Map<String,Object> indicators,UUID requestId) {
        if(requestId==null)throw Fallo.invalido("Falta identificador de solicitud.");
        var validos=IndicadoresPerfil.validar(indicators);
        if(!IndicadoresPerfil.faltantes(validos).isEmpty())throw Fallo.invalido("La sesión requiere los 15 indicadores sintéticos.");
        return tx.ejecutar(()->{
            repo.bloquear("owner:"+user.id());var previous=repo.solicitud(user.id(),requestId);
            if(previous.isPresent()) {
                var s=previous.get();if(!Objects.equals(s.parentId(),parentId)||!s.seed().equals(seed)||!IndicadoresPerfil.validar(s.indicators()).equals(validos))throw conflicto();
                return vista(s);
            }
            String id=UUID.randomUUID().toString();String learner=parentId==null?"synth-lab-"+id:sesion(user.id(),parentId).learnerId();
            var s=new Sesion(id,user.id(),learner,seed,parentId,clock.instant(),validos,requestId);repo.crear(s);
            analista.ejecutar(learner,id,validos,"laboratorio-sintetico-v1");
            // Snapshot de prerrequisitos explícitamente preparado para la demostración, no respuestas realizadas.
            planificador.registrar(new ContextoSintetico("synth-lab-"+id,learner,id,true,catalogo.activities().keySet()));
            return vista(s);
        });
    }
    public Vista obtener(UsuarioAutenticado user,String id){autorizar(user);return tx.ejecutar(()->vista(sesion(user.id(),id)));}
    private Vista vista(Sesion s){
        var informe=analista.consultar(s.learnerId(),s.id());var plan=planificador.consultar(s.learnerId(),s.id());var history=repo.historial(s.id());
        var lessons=new ArrayList<Leccion>();Map<String,EstadoEscenario> scenarios=new LinkedHashMap<>();
        for(var activity:plan.activities())if(activity.type().equals("microleccion"))lessons.add(new Leccion(activity.id(),contenido.texto(activity.id())));
        else {
            var previous=history.stream().filter(h->h.planId().equals(plan.id())&&h.activityId().equals(activity.id())&&h.type().equals("DECISION")).reduce((a,b)->b);
            scenarios.put(activity.id(),previous.map(a->a.result().scenario()).orElseGet(()->DatosLaboratorio.simular(contenido.escenario(activity.id()),List.of())));
        }
        var parent=s.parentId()==null?null:sesion(s.ownerId(),s.parentId());
        return new Vista(s,informe,plan,lessons,scenarios,history,parent==null?null:analista.consultar(parent.learnerId(),parent.id()));
    }
    public List<Resumen> listar(UsuarioAutenticado user){autorizar(user);return tx.ejecutar(()->repo.listar(user.id()).stream().map(s->{
        var v=vista(s);long done=v.history().stream().filter(a->a.planId().equals(v.plan().id())&&a.result().completed()).map(Accion::activityId).distinct().count();
        return new Resumen(s,v.report().profile(),v.report().status(),v.plan().status(),(int)done,v.plan().activities().size());
    }).toList());}
    public Resultado responder(UsuarioAutenticado user,String id,String planId,String activityId,int answer,UUID requestId){return actuar(user,id,planId,activityId,"RESPUESTA",Map.of("answer",answer),requestId,history->contenido.corregir(activityId,answer));}
    public Resultado decidir(UsuarioAutenticado user,String id,String planId,String activityId,int day,int quantity,UUID requestId){
        return actuar(user,id,planId,activityId,"DECISION",Map.of("day",day,"quantity",quantity),requestId,history->{
            var anterior=history.stream().filter(h->h.planId().equals(planId)&&h.activityId().equals(activityId)&&h.type().equals("DECISION")).reduce((a,b)->b);
            var orders=new ArrayList<>(anterior.map(a->a.result().scenario().orders()).orElse(List.of()));
            if(day!=orders.size())throw new Fallo(Fallo.Tipo.CONFLICTO,"El día ya cambió. Actualiza la sesión.");
            orders.add(quantity);var result=DatosLaboratorio.simular(contenido.escenario(activityId),orders);boolean finished=orders.size()==result.totalDays();
            return new Resultado(finished,null,finished?"Escenario sintético finalizado. Revisa servicio, costos y faltantes.":"Pedido registrado; la demanda del día fue atendida según el escenario.",null,result);
        });
    }
    private Resultado actuar(UsuarioAutenticado user,String id,String planId,String activityId,String type,Map<String,Object> input,UUID requestId,java.util.function.Function<List<Accion>,Resultado> evaluate){
        autorizar(user);if(requestId==null)throw Fallo.invalido("Falta identificador de solicitud.");
        return tx.ejecutar(()->{
            repo.bloquear("session:"+id);var s=sesion(user.id(),id);var history=repo.historial(id);
            var retry=history.stream().filter(a->a.requestId().equals(requestId)).findFirst();
            if(retry.isPresent()){var old=retry.get();if(!old.planId().equals(planId)||!old.activityId().equals(activityId)||!old.type().equals(type)||!old.input().equals(input))throw conflicto();return old.result();}
            var plan=planificador.consultar(s.learnerId(),id);
            if(!plan.id().equals(planId)||!plan.status().equals("PROPUESTA_PEDAGOGICA_SINTETICA"))throw new Fallo(Fallo.Tipo.CONFLICTO,"El plan no está disponible para ejecución.");
            var activity=plan.activities().stream().filter(a->a.id().equals(activityId)).findFirst().orElseThrow(()->Fallo.invalido("Actividad ajena al plan."));
            if(!activity.type().equals(type.equals("RESPUESTA")?"microleccion":"simulacion"))throw Fallo.invalido("Tipo de actividad incorrecto.");
            if(history.stream().anyMatch(a->a.planId().equals(planId)&&a.activityId().equals(activityId)&&a.result().completed()))throw new Fallo(Fallo.Tipo.CONFLICTO,"Esta actividad ya se completó. Inicia otra sesión para repetirla.");
            var result=evaluate.apply(history);repo.guardar(id,new Accion(requestId,planId,activityId,type,clock.instant(),input,result));return result;
        });
    }
    public Vista reevaluar(UsuarioAutenticado user,String id,Map<String,Object> indicators,UUID requestId){
        autorizar(user);return tx.ejecutar(()->{
            repo.bloquear("session:"+id);var s=sesion(user.id(),id);var plan=planificador.consultar(s.learnerId(),id);
            var done=repo.historial(id).stream().filter(a->a.planId().equals(plan.id())&&a.result().completed()).map(Accion::activityId).collect(java.util.stream.Collectors.toSet());
            if(!done.containsAll(plan.activities().stream().map(CatalogoRefuerzo.Actividad::id).toList())||plan.activities().isEmpty())throw new Fallo(Fallo.Tipo.CONFLICTO,"Completa las actividades del plan antes de reevaluar.");
            return crear(user,"Seguimiento",s.id(),indicators,requestId);
        });
    }
    private Fallo conflicto(){return new Fallo(Fallo.Tipo.CONFLICTO,"Identificador reutilizado con otro contenido.");}
}
