package com.stockquest.aprendizaje;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockquest.aprendizaje.Application.UnidadDeTrabajo;
import com.stockquest.aprendizaje.domain.Fallo;
import com.stockquest.aprendizaje.perfiles.Application.InformesPerfil;
import com.stockquest.aprendizaje.perfiles.domain.InformePerfil;
import com.stockquest.aprendizaje.refuerzo.Application.*;
import com.stockquest.aprendizaje.refuerzo.domain.*;
import com.stockquest.aprendizaje.refuerzo.Infrastructure.CatalogoRefuerzoJson;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AgenteRefuerzoTest {
    static final CatalogoRefuerzo CATALOGO=CatalogoRefuerzoJson.cargar(new ObjectMapper());
    static final UnidadDeTrabajo TX=new UnidadDeTrabajo(){public <T>T ejecutar(Supplier<T> s){return s.get();}};
    static InformePerfil informe(String perfil,Map<String,Object> indicadores) {
        return new InformePerfil("report","u","s","v1","hash",1,Instant.EPOCH,"CLASIFICADO",perfil,
            Map.of(),indicadores,List.of(),"fixture",true,"sintético");
    }
    static class Memoria implements PlanesRefuerzo {
        InformePerfil report;Map<String,ContextoSintetico> contexts=new LinkedHashMap<>();Map<String,PlanRefuerzo> plans=new LinkedHashMap<>();long cursor;
        public void bloquearSesion(String s){}
        public Optional<InformePerfil> informe(String u,String s,String v){return Optional.ofNullable(report).filter(i->i.userId().equals(u)&&i.simulationId().equals(s));}
        public void registrarContexto(ContextoSintetico c){var old=contexts.putIfAbsent(c.fixtureId(),c);if(old!=null&&!old.equals(c))throw new Fallo(Fallo.Tipo.CONFLICTO,"fixture");}
        public Optional<ContextoSintetico> contextoActual(String s){return contexts.values().stream().filter(c->c.simulationId().equals(s)).reduce((a,b)->b);}
        public Optional<PlanRefuerzo> buscar(String i,int r,String v,String f){return plans.values().stream().filter(p->p.reportId().equals(i)&&p.reportRevision()==r&&p.catalogVersion().equals(v)&&p.fixtureId().equals(f)).findFirst();}
        public void guardar(PlanRefuerzo p){plans.put(p.id(),p);}
        public long bloquearCursor(){return cursor;}
        public void avanzarCursor(long c){cursor=c;}
    }
    static ContextoSintetico contexto(Set<String> completed){return new ContextoSintetico("synth-demo","u","s",true,completed);}
    static PlanificarRefuerzo agente(Memoria repo,InformesPerfil informes){return new PlanificarRefuerzo(CATALOGO,repo,informes,TX,Clock.systemUTC(),"v1");}
    @Test void plantillasDeLosTresPerfilesSinInventarCambioDeClase() {
        var esperadas=Map.of("Apto",List.of("refuerzo-logistica","practica-2"),
            "Bloqueo_Cognitivo",List.of("refuerzo-inventarios","refuerzo-entregas","refuerzo-abastecimiento","practica-1"),
            "Exceso_Confianza",List.of("refuerzo-abastecimiento","refuerzo-costos","refuerzo-proteccion","practica-1"));
        for(var entry:esperadas.entrySet()) {
            var repo=new Memoria();repo.report=informe(entry.getKey(),Map.of());
            var plan=agente(repo,mock(InformesPerfil.class)).registrar(contexto(CATALOGO.activities().keySet()));
            assertEquals(entry.getValue(),plan.activities().stream().map(CatalogoRefuerzo.Actividad::id).toList());
            assertEquals("PROPUESTA_PEDAGOGICA_SINTETICA",plan.status());assertEquals(entry.getKey(),repo.report.profile());
            assertTrue(plan.synthetic());assertTrue(plan.missingPrerequisites().isEmpty());
        }
    }
    @Test void priorizaReglasDeduplicaLimitaYDifiereActividades() {
        var repo=new Memoria();repo.report=informe("Exceso_Confianza",Map.of("tasa_acierto_conceptual",0.5,"quiebres_stock_generados",2,"sobrecosto_almacenamiento",30));
        var plan=agente(repo,mock(InformesPerfil.class)).registrar(contexto(CATALOGO.activities().keySet()));
        assertEquals(List.of("refuerzo-inventarios","refuerzo-entregas","refuerzo-abastecimiento","practica-1"),plan.activities().stream().map(CatalogoRefuerzo.Actividad::id).toList());
        assertEquals(List.of("conceptos","faltantes","almacenamiento-costoso"),plan.matchedRules());
        assertEquals(List.of("refuerzo-costos","refuerzo-proteccion"),plan.deferredActivities());assertEquals(51,plan.estimatedMinutes());
    }
    @Test void requisitosPendientesNoSeDanPorCompletados() {
        var repo=new Memoria();repo.report=informe("Apto",Map.of());
        var plan=agente(repo,mock(InformesPerfil.class)).registrar(contexto(Set.of()));
        assertEquals("PENDIENTE_PRERREQUISITOS",plan.status());assertTrue(plan.missingPrerequisites().contains("practica-1"));
        assertTrue(plan.missingPrerequisites().contains("refuerzo-inventarios"));assertTrue(plan.completedActivities().isEmpty());
    }
    @Test void informeIncompletoSoloEsperaInformacion() {
        var repo=new Memoria();repo.report=new InformePerfil("report","u","s","v1","h",1,Instant.EPOCH,"DATOS_INSUFICIENTES",null,Map.of(),Map.of(),List.of("x"),"fixture",true,"");
        var plan=agente(repo,mock(InformesPerfil.class)).registrar(contexto(Set.of()));
        assertEquals("PENDIENTE_INFORMACION",plan.status());assertNull(plan.profile());assertTrue(plan.activities().isEmpty());assertEquals(0,plan.estimatedMinutes());
    }
    @Test void reintentoEsIdempotenteYRechazaDatosNoSinteticos() {
        var repo=new Memoria();repo.report=informe("Apto",Map.of());var agente=agente(repo,mock(InformesPerfil.class));
        assertEquals(agente.registrar(contexto(Set.of())),agente.registrar(contexto(Set.of())));assertEquals(1,repo.plans.size());
        assertThrows(Fallo.class,()->new ContextoSintetico("synth-no","u","s",false,Set.of()));
        assertThrows(Fallo.class,()->agente.registrar(contexto(Set.of("inventada"))));
        assertThrows(Fallo.class,()->agente.registrar(contexto(Set.of("refuerzo-inventarios"))));
        assertThrows(Fallo.class,()->agente.consultar("otro","s"));
    }
    @Test void omiteEventosSinContextoYRegistroPosteriorRecuperaInforme() {
        var repo=new Memoria();repo.report=informe("Apto",Map.of());var informes=mock(InformesPerfil.class);
        when(informes.eventos(0,25)).thenReturn(List.of(new InformesPerfil.EventoInforme(5,"InformePerfilGenerado",repo.report)));
        var agente=agente(repo,informes);assertEquals(1,agente.procesarPendientes(25));assertEquals(5,repo.cursor);assertTrue(repo.plans.isEmpty());
        agente.registrar(contexto(Set.of()));assertEquals(1,repo.plans.size());
    }
    @Test void dtoNoExponeSolucionesNiExplicacionesReservadas()throws Exception {
        var repo=new Memoria();repo.report=informe("Apto",Map.of());
        var plan=agente(repo,mock(InformesPerfil.class)).registrar(contexto(Set.of()));
        var mapper=new ObjectMapper().findAndRegisterModules();String json=mapper.writeValueAsString(plan);
        assertFalse(json.contains("correctIndex"));assertFalse(json.contains("explanation"));assertFalse(json.contains("observationCriterion"));
        assertTrue(json.contains("question"));assertTrue(json.contains("options"));
    }
}
