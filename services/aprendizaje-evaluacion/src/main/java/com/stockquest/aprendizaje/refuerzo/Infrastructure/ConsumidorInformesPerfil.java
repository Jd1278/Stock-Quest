package com.stockquest.aprendizaje.refuerzo.Infrastructure;

import com.stockquest.aprendizaje.refuerzo.Application.PlanificarRefuerzo;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="learning.reinforcement.enabled",havingValue="true",matchIfMissing=true)
public class ConsumidorInformesPerfil {
    private final PlanificarRefuerzo agente;
    public ConsumidorInformesPerfil(PlanificarRefuerzo agente){this.agente=agente;}
    @Scheduled(fixedDelayString="${learning.reinforcement.poll-ms:2000}")
    public void procesar(){agente.procesarPendientes(25);}
}
