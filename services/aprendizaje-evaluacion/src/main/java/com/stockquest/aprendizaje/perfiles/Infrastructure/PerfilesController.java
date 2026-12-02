package com.stockquest.aprendizaje.perfiles.Infrastructure;

import com.stockquest.aprendizaje.perfiles.Application.*;
import com.stockquest.aprendizaje.perfiles.domain.InformePerfil;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import com.stockquest.aprendizaje.domain.Fallo;
import java.util.*;

@RestController
@RequestMapping("/internal/profile-reports")
public class PerfilesController {
    public record Entrada(@NotBlank @Size(max=100) String userId,@NotNull Map<String,Object> indicators) {}
    private final AnalizarPerfil agente;private final InformesPerfil informes;
    public PerfilesController(AnalizarPerfil agente,InformesPerfil informes){this.agente=agente;this.informes=informes;}
    @PostMapping("/{simulationId}")
    public InformePerfil analizar(@PathVariable String simulationId,@Valid @RequestBody Entrada entrada) {
        return agente.ejecutar(entrada.userId(),simulationId,entrada.indicators(),"indicadores-internos-v1");
    }
    @GetMapping("/{simulationId}")
    public InformePerfil consultar(@PathVariable String simulationId,@RequestParam String userId){return agente.consultar(userId,simulationId);}
    @GetMapping("/events")
    public List<InformesPerfil.EventoInforme> eventos(@RequestParam(defaultValue="0") long after,@RequestParam(defaultValue="50") int limit) {
        if(after<0||limit<1||limit>100)throw Fallo.invalido("Cursor o límite inválido.");return informes.eventos(after,limit);
    }
}
