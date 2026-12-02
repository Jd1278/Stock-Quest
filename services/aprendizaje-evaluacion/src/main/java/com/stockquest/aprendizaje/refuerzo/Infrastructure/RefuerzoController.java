package com.stockquest.aprendizaje.refuerzo.Infrastructure;

import com.stockquest.aprendizaje.refuerzo.Application.PlanificarRefuerzo;
import com.stockquest.aprendizaje.refuerzo.domain.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/internal/reinforcement-plans")
public class RefuerzoController {
    public record Entrada(@NotBlank @Size(max=100) String userId,@NotBlank @Size(max=86) String fixtureId,
            @NotNull @AssertTrue Boolean synthetic,@NotNull @Size(max=100) Set<@NotBlank String> completedActivities){}
    private final PlanificarRefuerzo agente;
    public RefuerzoController(PlanificarRefuerzo agente){this.agente=agente;}
    @PostMapping("/{simulationId}")
    public PlanRefuerzo registrar(@PathVariable String simulationId,@Valid @RequestBody Entrada entrada) {
        return agente.registrar(new ContextoSintetico(entrada.fixtureId(),entrada.userId(),simulationId,Boolean.TRUE.equals(entrada.synthetic()),entrada.completedActivities()));
    }
    @GetMapping("/{simulationId}")
    public PlanRefuerzo consultar(@PathVariable String simulationId,@RequestParam String userId){return agente.consultar(userId,simulationId);}
}
