package com.stockquest.aprendizaje.laboratorio.Infrastructure;
import com.stockquest.aprendizaje.laboratorio.Application.LaboratorioAgentes;
import com.stockquest.aprendizaje.Infrastructure.AtributosHttp;
import com.stockquest.aprendizaje.domain.UsuarioAutenticado;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/internal/admin/agents/sessions")
public class LaboratorioController {
    public record Crear(@NotBlank String seed,@NotNull UUID requestId){}
    public record Responder(@NotBlank String planId,@NotBlank String activityId,@NotNull @Min(0) @Max(2) Integer answer,@NotNull UUID requestId){}
    public record Decidir(@NotBlank String planId,@NotBlank String activityId,@NotNull @Min(0) Integer day,@NotNull @Min(0) @Max(250) Integer quantity,@NotNull UUID requestId){}
    public record Reevaluar(@NotNull Map<String,Object> indicators,@NotNull UUID requestId){}
    private final LaboratorioAgentes app;
    public LaboratorioController(LaboratorioAgentes app){this.app=app;}
    @GetMapping public Object listar(@RequestAttribute(AtributosHttp.USUARIO) UsuarioAutenticado user){return app.listar(user);}
    @PostMapping public Object crear(@RequestAttribute(AtributosHttp.USUARIO) UsuarioAutenticado user,@Valid @RequestBody Crear b){return app.crear(user,b.seed(),b.requestId());}
    @GetMapping("/{id}") public Object obtener(@RequestAttribute(AtributosHttp.USUARIO) UsuarioAutenticado user,@PathVariable String id){return app.obtener(user,id);}
    @PostMapping("/{id}/answers") public Object responder(@RequestAttribute(AtributosHttp.USUARIO) UsuarioAutenticado user,@PathVariable String id,@Valid @RequestBody Responder b){return app.responder(user,id,b.planId(),b.activityId(),b.answer(),b.requestId());}
    @PostMapping("/{id}/decisions") public Object decidir(@RequestAttribute(AtributosHttp.USUARIO) UsuarioAutenticado user,@PathVariable String id,@Valid @RequestBody Decidir b){return app.decidir(user,id,b.planId(),b.activityId(),b.day(),b.quantity(),b.requestId());}
    @PostMapping("/{id}/reevaluations") public Object reevaluar(@RequestAttribute(AtributosHttp.USUARIO) UsuarioAutenticado user,@PathVariable String id,@Valid @RequestBody Reevaluar b){return app.reevaluar(user,id,b.indicators(),b.requestId());}
}
