package com.stockquest.aprendizaje.laboratorio.Infrastructure;
import com.stockquest.aprendizaje.laboratorio.Application.RepositorioLaboratorio;
import com.stockquest.aprendizaje.laboratorio.domain.DatosLaboratorio.*;
import com.stockquest.aprendizaje.Infrastructure.JsonPersistencia;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
public final class LaboratorioJdbc implements RepositorioLaboratorio {
    private final JdbcTemplate jdbc;private final JsonPersistencia json;private final String notificationOwner;
    public LaboratorioJdbc(JdbcTemplate j,JsonPersistencia p,String notificationOwner){jdbc=j;json=p;this.notificationOwner=notificationOwner;}
    public void bloquear(String key){jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(?,3))",rs->{},key);}
    public Optional<Sesion> buscar(String owner,String id){return jdbc.query("SELECT payload::text FROM learning_agent_lab_sessions WHERE owner_id=? AND id=?",(rs,n)->json.leer(rs.getString(1),Sesion.class),owner,id).stream().findFirst();}
    public Optional<Sesion> solicitud(String owner,UUID request){return jdbc.query("SELECT payload::text FROM learning_agent_lab_sessions WHERE owner_id=? AND request_id=?",(rs,n)->json.leer(rs.getString(1),Sesion.class),owner,request).stream().findFirst();}
    public List<Sesion> listar(String owner){return jdbc.query("SELECT payload::text FROM learning_agent_lab_sessions WHERE owner_id=? ORDER BY sequence DESC LIMIT 100",(rs,n)->json.leer(rs.getString(1),Sesion.class),owner);}
    public void crear(Sesion s){jdbc.update("INSERT INTO learning_agent_lab_sessions(id,owner_id,request_id,parent_id,payload) VALUES (?,?,?,?,?::jsonb)",s.id(),s.ownerId(),s.requestId(),s.parentId(),json.escribir(s));
        jdbc.update("INSERT INTO learning_simulation_inbox(event_id,simulation_id,user_id,payload_hash) VALUES (?,?,?,?)",UUID.randomUUID(),s.id(),s.learnerId(),"lab-synthetic-"+s.requestId());
        if(s.ownerId().equals(notificationOwner))jdbc.update("INSERT INTO learning_agent_notifications(session_id,owner_id) VALUES (?,?)",s.id(),s.ownerId());}
    public List<Accion> historial(String id){return jdbc.query("SELECT payload::text FROM learning_agent_lab_actions WHERE session_id=? ORDER BY sequence",(rs,n)->json.leer(rs.getString(1),Accion.class),id);}
    public void guardar(String id,Accion a){jdbc.update("INSERT INTO learning_agent_lab_actions(session_id,request_id,payload) VALUES (?,?,?::jsonb)",id,a.requestId(),json.escribir(a));}
}
