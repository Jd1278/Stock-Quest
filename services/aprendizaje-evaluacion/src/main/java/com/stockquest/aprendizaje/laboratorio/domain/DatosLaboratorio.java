package com.stockquest.aprendizaje.laboratorio.domain;

import com.stockquest.aprendizaje.domain.Fallo;
import com.stockquest.aprendizaje.perfiles.domain.InformePerfil;
import com.stockquest.aprendizaje.refuerzo.domain.PlanRefuerzo;
import java.time.Instant;
import java.util.*;

public final class DatosLaboratorio {
    private DatosLaboratorio(){}
    public record Sesion(String id,String ownerId,String learnerId,String seed,String parentId,Instant createdAt,Map<String,Object> indicators,UUID requestId){public Sesion{indicators=Map.copyOf(indicators);}}
    public record Accion(UUID requestId,String planId,String activityId,String type,Instant createdAt,Map<String,Object> input,Resultado result){}
    public record Resultado(boolean completed,Boolean correct,String feedback,Integer answerIndex,EstadoEscenario scenario){}
    public record EstadoEscenario(List<Integer> orders,List<Dia> timeline,int stock,double profit,double serviceRate,int totalDays,int maxOrder,Escenario rules){public EstadoEscenario{orders=List.copyOf(orders);timeline=List.copyOf(timeline);}}
    public record Dia(int day,int demand,int received,int ordered,int served,int lost,int stock,double cost){}
    public record Escenario(int initialStock,List<Integer> demand,int leadTime,double unitCost,double salePrice,double holdingCost,double shortageCost,double orderCost,int maxOrder){}
    public record Leccion(String activityId,String body){}
    public record Vista(Sesion session,InformePerfil report,PlanRefuerzo plan,List<Leccion> lessons,Map<String,EstadoEscenario> scenarios,List<Accion> history,InformePerfil previousReport){}
    public record Resumen(Sesion session,String profile,String reportStatus,String planStatus,int answeredActivities,int totalActivities){}
    public static EstadoEscenario simular(Escenario e,List<Integer> orders) {
        if(orders.size()>e.demand().size()||orders.stream().anyMatch(q->q==null||q<0||q>e.maxOrder()))throw Fallo.invalido("Pedido fuera del escenario.");
        int stock=e.initialStock(),servedTotal=0,lostTotal=0;double costs=stock*e.unitCost(),revenue=0;List<Dia> timeline=new ArrayList<>();
        for(int day=0;day<orders.size();day++) {
            int received=day>=e.leadTime()?orders.get(day-e.leadTime()):0;stock+=received;
            int demand=e.demand().get(day),served=Math.min(stock,demand),lost=demand-served;stock-=served;
            double cost=orders.get(day)*e.unitCost()+(orders.get(day)>0?e.orderCost():0)+stock*e.holdingCost()+lost*e.shortageCost();
            costs+=cost;revenue+=served*e.salePrice();servedTotal+=served;lostTotal+=lost;
            timeline.add(new Dia(day+1,demand,received,orders.get(day),served,lost,stock,cost));
        }
        return new EstadoEscenario(orders,timeline,stock,Math.round((revenue-costs)*100)/100.0,servedTotal+lostTotal==0?1.0:(double)servedTotal/(servedTotal+lostTotal),e.demand().size(),e.maxOrder(),e);
    }
}
