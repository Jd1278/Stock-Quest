package com.stockquest.aprendizaje;

import com.stockquest.aprendizaje.Infrastructure.*;
import com.stockquest.aprendizaje.perfiles.Application.*;
import com.stockquest.aprendizaje.perfiles.Infrastructure.*;
import com.stockquest.aprendizaje.progreso.Application.RecibirSimulacion;
import com.stockquest.aprendizaje.progreso.domain.EventoSimulacion;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

/** Requiere la misma base exclusiva y variables SQ_LEARNING_TEST_* que las IT existentes. */
class PerfilesPersistenciaIT {
    String usuario,sesion;InformesPerfilJdbc informes;AnalizarPerfil agente;EventoSimulacion evento;RecibirSimulacion recibir;
    @BeforeAll static void conectar(){PersistenciaAprendizajeIT.conectar();}
    @BeforeEach void preparar() {
        usuario="it-perfil-"+UUID.randomUUID();sesion="it-perfil-"+UUID.randomUUID();
        informes=new InformesPerfilJdbc(PersistenciaAprendizajeIT.jdbc,new JsonPersistencia(new ObjectMapper().registerModule(new JavaTimeModule())));
        agente=new AnalizarPerfil(new ClasificadorPerfilWeka(),informes,PersistenciaAprendizajeIT.tx,Clock.systemUTC());
        evento=new EventoSimulacion(UUID.randomUUID(),"SimulacionFinalizada",1,"simulacion-logistica",Instant.now(),sesion,1,"it",
            new EventoSimulacion.Datos(sesion,usuario,"scenario",80,12,0.8,Instant.now()));
        recibir=new RecibirSimulacion(PersistenciaAprendizajeIT.registro,PersistenciaAprendizajeIT.tx,PersistenciaAprendizajeIT.hechos,
            e->agente.ejecutar(e.data().userId(),e.data().simulationId(),Map.of(),"evento-v1"));
    }
    @AfterEach void limpiarPropios() {
        var jdbc=PersistenciaAprendizajeIT.jdbc;
        jdbc.update("DELETE FROM learning_profile_events WHERE report_id IN (SELECT id FROM learning_profile_reports WHERE user_id=?)",usuario);
        for(String table:List.of("learning_profile_reports","learning_simulation_inbox","learning_achievements","learning_outbox","learning_versions"))jdbc.update("DELETE FROM "+table+" WHERE user_id=?",usuario);
    }
    @Test void eventoRepetidoYEnriquecimientoConcurrenteNoDuplicanInformesNiPublicaciones()throws Exception {
        recibir.ejecutar(evento,"a".repeat(64));recibir.ejecutar(evento,"a".repeat(64));
        assertEquals("DATOS_INSUFICIENTES",agente.consultar(usuario,sesion).status());
        try(var pool=Executors.newFixedThreadPool(4)) {
            var tareas=new ArrayList<Callable<String>>();
            for(int i=0;i<8;i++)tareas.add(()->agente.ejecutar(usuario,sesion,AgentePerfilTest.indicadores(),"interno").id());
            Set<String> ids=new HashSet<>();for(var f:pool.invokeAll(tareas))ids.add(f.get());assertEquals(1,ids.size());
        }
        var informe=agente.consultar(usuario,sesion);assertEquals(2,informe.revision());assertEquals("CLASIFICADO",informe.status());
        assertEquals(1,PersistenciaAprendizajeIT.jdbc.queryForObject("SELECT count(*) FROM learning_profile_reports WHERE user_id=?",Integer.class,usuario));
        assertEquals(2,PersistenciaAprendizajeIT.jdbc.queryForObject("SELECT count(*) FROM learning_profile_events WHERE report_id=?::uuid",Integer.class,informe.id()));
        var eventos=informes.eventos(0,100).stream().filter(e->e.report().userId().equals(usuario)).toList();
        assertEquals(2,eventos.size());assertTrue(eventos.get(0).cursor()<eventos.get(1).cursor());
    }
    @Test void rollbackNoDejaInformeSinEventoNiEventoSinInforme() {
        assertThrows(IllegalStateException.class,()->PersistenciaAprendizajeIT.tx.ejecutar(()->{
            recibir.ejecutar(evento,"b".repeat(64));throw new IllegalStateException("Fallo simulado antes de commit");
        }));
        assertEquals(0,PersistenciaAprendizajeIT.jdbc.queryForObject("SELECT count(*) FROM learning_profile_reports WHERE user_id=?",Integer.class,usuario));
        assertEquals(0,PersistenciaAprendizajeIT.jdbc.queryForObject("SELECT count(*) FROM learning_simulation_inbox WHERE user_id=?",Integer.class,usuario));
    }
}
