package com.stockquest.aprendizaje;

import com.fasterxml.jackson.databind.JsonNode;
import com.stockquest.aprendizaje.Infrastructure.AprendizajeApplication;
import com.stockquest.aprendizaje.refuerzo.domain.CatalogoRefuerzo;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.net.URI;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes=AprendizajeApplication.class,webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties={"learning.reinforcement.enabled=true","learning.reinforcement.poll-ms=50","learning.progress.enabled=false"})
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class RefuerzoFlujoHttpIT {
    static final String TOKEN="http-test-service-token-at-least-32-characters",EVENT_TOKEN="http-test-event-token-at-least-32-characters";
    @DynamicPropertySource static void propiedades(DynamicPropertyRegistry registry) {
        String url=PersistenciaAprendizajeIT.required("SQ_LEARNING_TEST_JDBC_URL");
        if(!url.startsWith("jdbc:postgresql://")||!URI.create(url.substring(5)).getPath().matches("/(stockquest_test_learning|sq_test_learning_[A-Za-z0-9_]+)"))throw new IllegalStateException("Base de pruebas exclusiva requerida");
        registry.add("spring.datasource.url",()->url);
        registry.add("spring.datasource.username",()->PersistenciaAprendizajeIT.required("SQ_LEARNING_TEST_DB_USER"));
        registry.add("spring.datasource.password",()->PersistenciaAprendizajeIT.required("SQ_LEARNING_TEST_DB_PASSWORD"));
        registry.add("learning.service-token",()->TOKEN);registry.add("learning.event-token",()->EVENT_TOKEN);
    }
    @Autowired TestRestTemplate http;@Autowired JdbcTemplate jdbc;@Autowired PlatformTransactionManager manager;@Autowired CatalogoRefuerzo catalogo;
    String usuario="it-http-"+UUID.randomUUID(),sesion="it-http-"+UUID.randomUUID();
    ResponseEntity<JsonNode> request(String path,HttpMethod method,Object body,String header,String token) {
        var headers=new HttpHeaders();headers.set(header,token);headers.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange(path,method,new HttpEntity<>(body,headers),JsonNode.class);
    }
    @AfterEach void limpiar() {
        new TransactionTemplate(manager).executeWithoutResult(status->{
            jdbc.queryForObject("SELECT last_cursor FROM learning_reinforcement_consumer WHERE id=1 FOR UPDATE",Long.class);
            for(String table:List.of("learning_reinforcement_plans","learning_reinforcement_contexts"))jdbc.update("DELETE FROM "+table+" WHERE user_id=?",usuario);
            jdbc.update("DELETE FROM learning_profile_events WHERE report_id IN (SELECT id FROM learning_profile_reports WHERE user_id=?)",usuario);
            for(String table:List.of("learning_profile_reports","learning_simulation_inbox","learning_achievements","learning_outbox","learning_versions"))jdbc.update("DELETE FROM "+table+" WHERE user_id=?",usuario);
        });
    }
    @Test void eventoPrimerAgenteYConsumidorAutomaticoGeneranPlanPorHttp()throws Exception {
        String ruta="/internal/reinforcement-plans/"+sesion;
        assertEquals(401,http.getForEntity(ruta+"?userId="+usuario,String.class).getStatusCode().value());
        var data=Map.of("simulationId",sesion,"userId",usuario,"scenarioId","synthetic-scenario","score",80,"profit",12,"serviceRate",0.8,"completedAt","2026-12-01T12:00:00Z");
        var event=Map.of("eventId",UUID.randomUUID().toString(),"type","SimulacionFinalizada","schemaVersion",1,"producer","simulacion-logistica",
            "occurredAt","2026-12-01T12:00:00Z","aggregateId",sesion,"aggregateVersion",1,"correlationId","synthetic-http-test","data",data);
        assertEquals(204,request("/internal/events",HttpMethod.POST,event,"X-StockQuest-Event-Token",EVENT_TOKEN).getStatusCode().value());
        var context=Map.of("userId",usuario,"fixtureId","synth-"+UUID.randomUUID(),"synthetic",true,"completedActivities",catalogo.activities().keySet());
        var initial=request(ruta,HttpMethod.POST,context,"X-StockQuest-Service-Token",TOKEN);
        assertEquals(200,initial.getStatusCode().value());assertEquals("PENDIENTE_INFORMACION",initial.getBody().path("status").asText());
        var classified=request("/internal/profile-reports/"+sesion,HttpMethod.POST,Map.of("userId",usuario,"indicators",AgentePerfilTest.indicadores()),"X-StockQuest-Service-Token",TOKEN);
        assertEquals(200,classified.getStatusCode().value());
        JsonNode result=null;
        for(int i=0;i<100;i++) {
            var response=request(ruta+"?userId="+usuario,HttpMethod.GET,null,"X-StockQuest-Service-Token",TOKEN);
            if(response.getStatusCode().value()==200&&response.getBody().path("reportRevision").asInt()==2){result=response.getBody();break;}
            Thread.sleep(50);
        }
        assertNotNull(result,"El consumidor programado no publicó el plan de revisión 2");
        assertEquals("PROPUESTA_PEDAGOGICA_SINTETICA",result.path("status").asText());assertTrue(result.path("synthetic").asBoolean());
        assertFalse(result.toString().contains("correctIndex"));
        assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM learning_reinforcement_plans WHERE user_id=?",Integer.class,usuario));
    }
}
