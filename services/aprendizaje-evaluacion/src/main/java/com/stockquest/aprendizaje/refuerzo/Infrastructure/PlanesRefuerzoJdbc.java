package com.stockquest.aprendizaje.refuerzo.Infrastructure;

import com.stockquest.aprendizaje.Infrastructure.JsonPersistencia;
import com.stockquest.aprendizaje.domain.Fallo;
import com.stockquest.aprendizaje.perfiles.domain.InformePerfil;
import com.stockquest.aprendizaje.refuerzo.Application.PlanesRefuerzo;
import com.stockquest.aprendizaje.refuerzo.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;

public final class PlanesRefuerzoJdbc implements PlanesRefuerzo {
    private final JdbcTemplate jdbc;private final JsonPersistencia json;
    public PlanesRefuerzoJdbc(JdbcTemplate jdbc,JsonPersistencia json){this.jdbc=jdbc;this.json=json;}
    @Override public void bloquearSesion(String id){jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(?,2))",rs->{},id);}
    @Override public Optional<InformePerfil> informe(String usuario,String sesion,String version) {
        return jdbc.query("SELECT payload::text FROM learning_profile_reports WHERE user_id=? AND simulation_id=? AND model_version=?",
            (rs,n)->json.leer(rs.getString(1),InformePerfil.class),usuario,sesion,version).stream().findFirst();
    }
    @Override public void registrarContexto(ContextoSintetico c) {
        jdbc.update("INSERT INTO learning_reinforcement_contexts(fixture_id,user_id,simulation_id,payload) VALUES (?,?,?,?::jsonb) ON CONFLICT(fixture_id) DO NOTHING",
            c.fixtureId(),c.userId(),c.simulationId(),json.escribir(c));
        var original=jdbc.queryForObject("SELECT payload::text FROM learning_reinforcement_contexts WHERE fixture_id=?",String.class,c.fixtureId());
        if(!json.leer(original,ContextoSintetico.class).equals(c))throw new Fallo(Fallo.Tipo.CONFLICTO,"El fixture ya existe con otro contenido; usa un nuevo identificador para un nuevo progreso sintético.");
    }
    @Override public Optional<ContextoSintetico> contextoActual(String sesion) {
        return jdbc.query("SELECT payload::text FROM learning_reinforcement_contexts WHERE simulation_id=? ORDER BY sequence DESC LIMIT 1",
            (rs,n)->json.leer(rs.getString(1),ContextoSintetico.class),sesion).stream().findFirst();
    }
    @Override public Optional<PlanRefuerzo> buscar(String informe,int revision,String version,String fixture) {
        return jdbc.query("SELECT payload::text FROM learning_reinforcement_plans WHERE report_id=?::uuid AND report_revision=? AND catalog_version=? AND fixture_id=?",
            (rs,n)->json.leer(rs.getString(1),PlanRefuerzo.class),informe,revision,version,fixture).stream().findFirst();
    }
    @Override public void guardar(PlanRefuerzo plan) {
        jdbc.update("""
            INSERT INTO learning_reinforcement_plans(id,report_id,report_revision,catalog_version,fixture_id,user_id,simulation_id,payload)
            VALUES (?::uuid,?::uuid,?,?,?,?,?,?::jsonb)
            """,plan.id(),plan.reportId(),plan.reportRevision(),plan.catalogVersion(),plan.fixtureId(),plan.userId(),plan.simulationId(),json.escribir(plan));
    }
    @Override public long bloquearCursor(){return jdbc.queryForObject("SELECT last_cursor FROM learning_reinforcement_consumer WHERE id=1 FOR UPDATE",Long.class);}
    @Override public void avanzarCursor(long cursor){jdbc.update("UPDATE learning_reinforcement_consumer SET last_cursor=? WHERE id=1",cursor);}
}
