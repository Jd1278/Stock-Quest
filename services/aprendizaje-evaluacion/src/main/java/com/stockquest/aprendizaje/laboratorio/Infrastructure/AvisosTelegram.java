package com.stockquest.aprendizaje.laboratorio.Infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;

/** Avisos genéricos. Nunca registra token, respuesta remota ni contenido del informe. */
@Component
@ConditionalOnProperty(name="learning.telegram.enabled",havingValue="true")
public final class AvisosTelegram {
 private final JdbcTemplate jdbc;private final ObjectMapper mapper;private final String owner,chat,url;private final URI endpoint;
 private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
 public AvisosTelegram(JdbcTemplate jdbc,ObjectMapper mapper,@Value("${learning.telegram.token:}") String token,@Value("${learning.telegram.chat-id:}") String chat,@Value("${learning.telegram.owner-id:}") String owner,@Value("${learning.telegram.app-url:}") String url){
  if(!token.matches("[0-9]+:[A-Za-z0-9_-]{20,}")||!chat.matches("[1-9][0-9]*")||owner.isBlank())throw new IllegalArgumentException("Configura token, chat personal y gestor para Telegram.");
  URI app=URI.create(url);if(!"https".equals(app.getScheme())||app.getHost()==null||app.getUserInfo()!=null||app.getQuery()!=null||app.getFragment()!=null)throw new IllegalArgumentException("Telegram requiere una URL HTTPS de la aplicación sin credenciales ni parámetros.");
  this.jdbc=jdbc;this.mapper=mapper;this.chat=chat;this.owner=owner;this.url=url.replaceAll("/+$","");this.endpoint=URI.create("https://api.telegram.org/bot"+token+"/sendMessage");
 }
 public static Map<String,Object> mensaje(String chat,String url,String session){return Map.of("chat_id",chat,"text","Stock-Quest: tienes un nuevo informe sintético para consultar.\n"+url+"/agentes?sesion="+session,"link_preview_options",Map.of("is_disabled",true));}
 @Scheduled(fixedDelayString="${learning.telegram.poll-ms:15000}")
 public void enviarPendiente(){
  // Reclamo atómico: seis intentos máximo y arrendamiento superior al timeout HTTP.
  var ids=jdbc.queryForList("UPDATE learning_agent_notifications SET attempts=attempts+1,next_attempt_at=now()+interval '5 minutes',last_status='ENVIANDO' WHERE session_id=(SELECT session_id FROM learning_agent_notifications WHERE owner_id=? AND sent_at IS NULL AND attempts<6 AND next_attempt_at<=now() ORDER BY next_attempt_at FOR UPDATE SKIP LOCKED LIMIT 1) RETURNING session_id",String.class,owner);
  for(String id:ids){String status="ERROR_RED";boolean success=false;
   try{var request=HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(10)).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(mensaje(chat,url,id)))).build();var response=client.send(request,HttpResponse.BodyHandlers.ofString());success=response.statusCode()==200&&mapper.readTree(response.body()).path("ok").asBoolean();status=success?"ENVIADO":"HTTP_"+response.statusCode();}
   catch(InterruptedException e){Thread.currentThread().interrupt();}catch(Exception ignored){/* No filtrar secretos del cliente HTTP a los registros. */}
   if(success)jdbc.update("UPDATE learning_agent_notifications SET sent_at=now(),last_status=? WHERE session_id=?",status,id);
   else jdbc.update("UPDATE learning_agent_notifications SET last_status=? WHERE session_id=?",status,id);
  }
 }
}
