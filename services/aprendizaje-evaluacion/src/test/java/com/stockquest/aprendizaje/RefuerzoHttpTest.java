package com.stockquest.aprendizaje;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockquest.aprendizaje.Infrastructure.*;
import com.stockquest.aprendizaje.refuerzo.Application.PlanificarRefuerzo;
import com.stockquest.aprendizaje.refuerzo.Infrastructure.RefuerzoController;
import org.junit.jupiter.api.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RefuerzoHttpTest {
    MockMvc mvc;PlanificarRefuerzo agente;static final String TOKEN="refuerzo-test-token-at-least-32-characters";
    static final String BODY="{\"userId\":\"u\",\"fixtureId\":\"synth-demo\",\"synthetic\":true,\"completedActivities\":[]}";
    @BeforeEach void setup(){
        agente=mock(PlanificarRefuerzo.class);var mapper=new ObjectMapper().findAndRegisterModules();JsonHttp.configurar(mapper);
        mvc=MockMvcBuilders.standaloneSetup(new RefuerzoController(agente)).setControllerAdvice(new ErroresHttp())
            .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper)).addFilters(new FiltroServicio(TOKEN,mapper)).build();
    }
    @Test void lecturaYEscrituraRequierenCredencial()throws Exception {
        mvc.perform(get("/internal/reinforcement-plans/s?userId=u")).andExpect(status().isUnauthorized());
        mvc.perform(post("/internal/reinforcement-plans/s").contentType("application/json").content(BODY)).andExpect(status().isUnauthorized());verifyNoInteractions(agente);
    }
    @Test void rechazaNoSinteticoOInformeInyectado()throws Exception {
        for(String body:new String[]{BODY.replace("true","false"),BODY.replace("\"synthetic\":true,",""),BODY.replace("synth-demo","real-demo"),BODY.replace("\"completedActivities\":[]","\"completedActivities\":[],\"profile\":\"Apto\"")})
            mvc.perform(post("/internal/reinforcement-plans/s").header("X-StockQuest-Service-Token",TOKEN).contentType("application/json").content(body)).andExpect(status().isBadRequest());
        verifyNoInteractions(agente);
    }
    @Test void aceptaSobreSinteticoSinRecibirLaClasificacionDelCliente()throws Exception {
        mvc.perform(post("/internal/reinforcement-plans/s").header("X-StockQuest-Service-Token",TOKEN).contentType("application/json").content(BODY)).andExpect(status().isOk());
        verify(agente).registrar(argThat(c->c.synthetic()&&c.fixtureId().equals("synth-demo")&&c.simulationId().equals("s")));
    }
}
