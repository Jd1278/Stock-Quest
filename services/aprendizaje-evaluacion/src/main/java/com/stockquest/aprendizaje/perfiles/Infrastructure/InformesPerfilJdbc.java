package com.stockquest.aprendizaje.perfiles.Infrastructure;

import com.stockquest.aprendizaje.Infrastructure.JsonPersistencia;
import com.stockquest.aprendizaje.perfiles.Application.InformesPerfil;
import com.stockquest.aprendizaje.perfiles.domain.InformePerfil;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;

public final class InformesPerfilJdbc implements InformesPerfil {
    private final JdbcTemplate jdbc;private final JsonPersistencia json;
    public InformesPerfilJdbc(JdbcTemplate jdbc,JsonPersistencia json){this.jdbc=jdbc;this.json=json;}
    @Override public void bloquear(String sesion){jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(?,1))",rs->{},sesion);}
    @Override public boolean sesionPertenece(String sesion,String usuario){return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM learning_simulation_inbox WHERE simulation_id=? AND user_id=?)",Boolean.class,sesion,usuario));}
    @Override public Optional<InformePerfil> buscar(String sesion,String version) {
        return jdbc.query("SELECT payload::text FROM learning_profile_reports WHERE simulation_id=? AND model_version=?",
            (rs,n)->json.leer(rs.getString(1),InformePerfil.class),sesion,version).stream().findFirst();
    }
    @Override public void guardarYPublicar(InformePerfil informe) {
        String payload=json.escribir(informe);
        jdbc.update("""
            INSERT INTO learning_profile_reports(id,simulation_id,user_id,model_version,revision,payload)
            VALUES (?::uuid,?,?,?,?,?::jsonb) ON CONFLICT(simulation_id,model_version)
            DO UPDATE SET revision=excluded.revision,payload=excluded.payload
            """,informe.id(),informe.simulationId(),informe.userId(),informe.modelVersion(),informe.revision(),payload);
        // Serializa la asignación de cursores hasta commit: un lector no omite commits tardíos.
        jdbc.query("SELECT pg_advisory_xact_lock(672491830)",rs->{});
        jdbc.update("INSERT INTO learning_profile_events(report_id,revision,payload) VALUES (?::uuid,?,?::jsonb)",informe.id(),informe.revision(),payload);
    }
    @Override public List<EventoInforme> eventos(long after,int limit) {
        return jdbc.query("SELECT sequence,payload::text FROM learning_profile_events WHERE sequence>? ORDER BY sequence LIMIT ?",
            (rs,n)->new EventoInforme(rs.getLong(1),"InformePerfilGenerado",json.leer(rs.getString(2),InformePerfil.class)),after,limit);
    }
}
