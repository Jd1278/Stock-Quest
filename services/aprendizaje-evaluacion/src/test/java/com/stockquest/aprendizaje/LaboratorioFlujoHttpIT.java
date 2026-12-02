package com.stockquest.aprendizaje;

import com.fasterxml.jackson.databind.JsonNode;
import com.stockquest.aprendizaje.Application.IdentidadActual;
import com.stockquest.aprendizaje.Infrastructure.AprendizajeApplication;
import com.stockquest.aprendizaje.domain.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(classes=AprendizajeApplication.class,webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
 properties={"learning.reinforcement.enabled=false","learning.progress.enabled=false"})
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class LaboratorioFlujoHttpIT {
 @DynamicPropertySource static void properties(DynamicPropertyRegistry r){RefuerzoFlujoHttpIT.propiedades(r);}
 @Autowired TestRestTemplate http; @Autowired JdbcTemplate jdbc; @MockBean IdentidadActual identity;
 String owner="lab-it-"+UUID.randomUUID(); final String base="/internal/admin/agents/sessions";
 @BeforeEach void identities(){when(identity.resolver(any())).thenAnswer(i->{String bearer=i.getArgument(0);if(bearer==null)throw new Fallo(Fallo.Tipo.SIN_SESION,"Identidad requerida");return new UsuarioAutenticado(bearer.equals("Bearer other")?"other":owner,bearer.equals("Bearer learner")?UsuarioAutenticado.Rol.APRENDIZ:UsuarioAutenticado.Rol.GESTOR_PEDAGOGICO);});}
 ResponseEntity<JsonNode> call(String path,HttpMethod method,Object body,String bearer){var h=new HttpHeaders();h.set("X-StockQuest-Service-Token",RefuerzoFlujoHttpIT.TOKEN);if(bearer!=null)h.setBearerAuth(bearer);return http.exchange(path,method,new HttpEntity<>(body,h),JsonNode.class);}
 JsonNode post(String path,Object body){var r=call(path,HttpMethod.POST,body,"manager");assertEquals(200,r.getStatusCode().value(),()->String.valueOf(r.getBody()));return r.getBody();}
 @AfterEach void cleanup(){
  var users=jdbc.queryForList("SELECT DISTINCT payload->>'learnerId' FROM learning_agent_lab_sessions WHERE owner_id=?",String.class,owner);
  jdbc.update("DELETE FROM learning_agent_lab_actions WHERE session_id IN (SELECT id FROM learning_agent_lab_sessions WHERE owner_id=?)",owner);
  jdbc.update("DELETE FROM learning_agent_lab_sessions WHERE owner_id=?",owner);
  for(var user:users){for(var table:List.of("learning_reinforcement_plans","learning_reinforcement_contexts"))jdbc.update("DELETE FROM "+table+" WHERE user_id=?",user);
   jdbc.update("DELETE FROM learning_profile_events WHERE report_id IN (SELECT id FROM learning_profile_reports WHERE user_id=?)",user);
   for(var table:List.of("learning_profile_reports","learning_simulation_inbox"))jdbc.update("DELETE FROM "+table+" WHERE user_id=?",user);}
 }
 @Test void flujoCompletoConReintentosPropiedadYReevaluacionSinMejoraForzada(){
  var body=Map.of("seed","Bloqueo_Cognitivo","requestId",UUID.randomUUID());var initial=post(base,body);String id=initial.path("session").path("id").asText(),path=base+"/"+id,plan=initial.path("plan").path("id").asText();
  assertEquals("Bloqueo_Cognitivo",initial.path("report").path("profile").asText());assertEquals(id,post(base,body).path("session").path("id").asText());
  assertFalse(initial.toString().contains("correctIndex"));assertTrue(initial.path("history").isEmpty());assertFalse(initial.path("lessons").get(0).path("body").asText().isBlank());
  assertEquals(404,call(path,HttpMethod.GET,null,"other").getStatusCode().value());assertEquals(403,call(path,HttpMethod.GET,null,"learner").getStatusCode().value());assertEquals(401,call(path,HttpMethod.GET,null,null).getStatusCode().value());
  assertEquals(409,call(path+"/reevaluations",HttpMethod.POST,Map.of("requestId",UUID.randomUUID(),"indicators",initial.path("session").path("indicators")),"manager").getStatusCode().value());
  int actions=0;
  for(var a:initial.path("plan").path("activities")){
   String activity=a.path("id").asText();
   if(a.path("type").asText().equals("microleccion")){
    boolean complete=false;for(int answer=0;answer<3&&!complete;answer++){
     UUID rid=UUID.randomUUID();var input=Map.of("requestId",rid,"planId",plan,"activityId",activity,"answer",answer);var result=post(path+"/answers",input);actions++;
     assertEquals(result,post(path+"/answers",input));assertFalse(result.path("feedback").asText().isBlank());complete=result.path("completed").asBoolean();
     assertEquals(409,call(path+"/answers",HttpMethod.POST,Map.of("requestId",rid,"planId",plan,"activityId",activity,"answer",(answer+1)%3),"manager").getStatusCode().value());
    }assertTrue(complete);
   }else{
    int days=initial.path("scenarios").path(activity).path("totalDays").asInt();assertTrue(days>0);
    assertEquals(409,call(path+"/decisions",HttpMethod.POST,Map.of("requestId",UUID.randomUUID(),"planId",plan,"activityId",activity,"day",1,"quantity",0),"manager").getStatusCode().value());
    for(int day=0;day<days;day++){var input=Map.of("requestId",UUID.randomUUID(),"planId",plan,"activityId",activity,"day",day,"quantity",0);var result=post(path+"/decisions",input);actions++;assertEquals(day==days-1,result.path("completed").asBoolean());assertEquals(result,post(path+"/decisions",input));}
   }
  }
  assertEquals(actions,call(path,HttpMethod.GET,null,"manager").getBody().path("history").size());
  var follow=Map.of("requestId",UUID.randomUUID(),"indicators",initial.path("session").path("indicators"));var next=post(path+"/reevaluations",follow);
  assertEquals(id,next.path("session").path("parentId").asText());assertEquals(initial.path("report").path("profile"),next.path("report").path("profile"));assertEquals(initial.path("report"),next.path("previousReport"));assertEquals(next,post(path+"/reevaluations",follow));
  assertEquals(initial.path("report"),call(path,HttpMethod.GET,null,"manager").getBody().path("report"));assertEquals(2,call(base,HttpMethod.GET,null,"manager").getBody().size());
 }
 @Test void semillasClasificanLosTresPerfiles(){for(var seed:List.of("Apto","Bloqueo_Cognitivo","Exceso_Confianza")){var v=post(base,Map.of("seed",seed,"requestId",UUID.randomUUID()));assertEquals(seed,v.path("report").path("profile").asText());assertFalse(v.path("plan").path("activities").isEmpty());}}
}
