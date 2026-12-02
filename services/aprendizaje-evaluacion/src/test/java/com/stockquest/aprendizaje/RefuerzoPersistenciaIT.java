package com.stockquest.aprendizaje;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockquest.aprendizaje.Infrastructure.JsonPersistencia;
import com.stockquest.aprendizaje.domain.Fallo;
import com.stockquest.aprendizaje.perfiles.Application.AnalizarPerfil;
import com.stockquest.aprendizaje.perfiles.Infrastructure.*;
import com.stockquest.aprendizaje.refuerzo.Application.PlanificarRefuerzo;
import com.stockquest.aprendizaje.refuerzo.domain.*;
import com.stockquest.aprendizaje.refuerzo.Infrastructure.*;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RefuerzoPersistenciaIT {
    String usuario,sesion,fixture;ClasificadorPerfilWeka modelo;InformesPerfilJdbc informes;PlanesRefuerzoJdbc planes;
    CatalogoRefuerzo catalogo;AnalizarPerfil primero;PlanificarRefuerzo segundo;
    ObjectMapper mapper=new ObjectMapper().findAndRegisterModules();
    @BeforeAll static void conectar(){PersistenciaAprendizajeIT.conectar();}
    @BeforeEach void preparar(){
        usuario="it-refuerzo-"+UUID.randomUUID();sesion="it-refuerzo-"+UUID.randomUUID();fixture="synth-"+UUID.randomUUID();
        var jdbc=PersistenciaAprendizajeIT.jdbc;var json=new JsonPersistencia(mapper);modelo=new ClasificadorPerfilWeka();
        informes=new InformesPerfilJdbc(jdbc,json);planes=new PlanesRefuerzoJdbc(jdbc,json);catalogo=CatalogoRefuerzoJson.cargar(mapper);
        primero=new AnalizarPerfil(modelo,informes,PersistenciaAprendizajeIT.tx,Clock.systemUTC());
        segundo=agente(planes);
        jdbc.update("INSERT INTO learning_simulation_inbox(event_id,simulation_id,user_id,payload_hash) VALUES (?::uuid,?,?,?)",UUID.randomUUID().toString(),sesion,usuario,"c".repeat(64));
    }
    PlanificarRefuerzo agente(PlanesRefuerzoJdbc repo){return new PlanificarRefuerzo(catalogo,repo,informes,PersistenciaAprendizajeIT.tx,Clock.systemUTC(),modelo.version());}
    ContextoSintetico contexto(){return new ContextoSintetico(fixture,usuario,sesion,true,catalogo.activities().keySet());}
    void consumir(){for(int i=0;i<20;i++)if(segundo.procesarPendientes(100)==0)return;fail("Cola no drenada en el límite de prueba");}
    int numeroPlanes(){return PersistenciaAprendizajeIT.jdbc.queryForObject("SELECT count(*) FROM learning_reinforcement_plans WHERE user_id=?",Integer.class,usuario);}
    @AfterEach void limpiar(){
        var jdbc=PersistenciaAprendizajeIT.jdbc;
        for(String table:List.of("learning_reinforcement_plans","learning_reinforcement_contexts"))jdbc.update("DELETE FROM "+table+" WHERE user_id=?",usuario);
        jdbc.update("DELETE FROM learning_profile_events WHERE report_id IN (SELECT id FROM learning_profile_reports WHERE user_id=?)",usuario);
        jdbc.update("DELETE FROM learning_profile_reports WHERE user_id=?",usuario);jdbc.update("DELETE FROM learning_simulation_inbox WHERE user_id=?",usuario);
    }
    @Test void flujoRealWekaInformePlanYReintentoConservaHistorial()throws Exception {
        primero.ejecutar(usuario,sesion,Map.of(),"fixture-sintetico-v1");
        var pendiente=segundo.registrar(contexto());assertEquals("PENDIENTE_INFORMACION",pendiente.status());consumir();
        var informe=primero.ejecutar(usuario,sesion,AgentePerfilTest.indicadores(),"fixture-sintetico-v1");
        consumir();var plan=segundo.consultar(usuario,sesion);
        assertEquals("PROPUESTA_PEDAGOGICA_SINTETICA",plan.status());assertEquals(informe.profile(),plan.profile());assertEquals(2,plan.reportRevision());
        assertEquals(2,numeroPlanes());assertEquals(plan,segundo.registrar(contexto()));consumir();assertEquals(2,numeroPlanes());
        assertNotEquals(plan.id(),pendiente.id());assertEquals(informe.id(),plan.reportId());assertEquals(catalogo.sha256(),plan.catalogSha256());
        assertTrue(plan.activities().size()<=4);assertTrue(plan.synthetic());
        // Ejemplo verificable, exclusivamente ficticio; no se conservan fixtures en la base.
        Files.writeString(Path.of("target/demo-agentes-sinteticos.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(Map.of("synthetic",true,"report",informe,"initialPlan",pendiente,"plan",plan)));
    }
    @Test void registrosConcurrentesNoDuplicanPlanYFixtureEsInmutable()throws Exception {
        primero.ejecutar(usuario,sesion,AgentePerfilTest.indicadores(),"fixture-sintetico-v1");
        try(var pool=Executors.newFixedThreadPool(4)) {
            List<Callable<String>> jobs=new ArrayList<>();for(int i=0;i<8;i++)jobs.add(()->segundo.registrar(contexto()).id());
            Set<String> ids=new HashSet<>();for(var future:pool.invokeAll(jobs,20,TimeUnit.SECONDS))ids.add(future.get());assertEquals(1,ids.size());
        }
        assertEquals(1,numeroPlanes());
        assertEquals(Fallo.Tipo.CONFLICTO,assertThrows(Fallo.class,()->segundo.registrar(new ContextoSintetico(fixture,usuario,sesion,true,Set.of()))).tipo());
        assertEquals(Fallo.Tipo.NO_ENCONTRADO,assertThrows(Fallo.class,()->segundo.registrar(new ContextoSintetico("synth-ajeno","otro",sesion,true,Set.of()))).tipo());
        var nuevo=new ContextoSintetico(fixture+"-v2",usuario,sesion,true,Set.of());
        var plan=segundo.registrar(nuevo);assertEquals("PENDIENTE_PRERREQUISITOS",plan.status());assertEquals(plan,segundo.consultar(usuario,sesion));assertEquals(2,numeroPlanes());
    }
    @Test void falloReviertePlanYCursorYPermiteReintentar() {
        primero.ejecutar(usuario,sesion,Map.of(),"fixture-sintetico-v1");segundo.registrar(contexto());consumir();
        primero.ejecutar(usuario,sesion,AgentePerfilTest.indicadores(),"fixture-sintetico-v1");
        var jdbc=PersistenciaAprendizajeIT.jdbc;long cursor=jdbc.queryForObject("SELECT last_cursor FROM learning_reinforcement_consumer WHERE id=1",Long.class);
        var falla=spy(planes);doAnswer(call->{call.callRealMethod();throw new IllegalStateException("Fallo de prueba después de guardar");}).when(falla).guardar(any());
        assertThrows(IllegalStateException.class,()->agente(falla).procesarPendientes(100));
        assertEquals(1,numeroPlanes());assertEquals(cursor,jdbc.queryForObject("SELECT last_cursor FROM learning_reinforcement_consumer WHERE id=1",Long.class));
        consumir();assertEquals(2,numeroPlanes());assertEquals(2,segundo.consultar(usuario,sesion).reportRevision());
    }
}
