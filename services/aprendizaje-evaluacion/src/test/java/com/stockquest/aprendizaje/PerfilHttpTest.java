package com.stockquest.aprendizaje;

import com.stockquest.aprendizaje.Infrastructure.*;
import com.stockquest.aprendizaje.perfiles.Application.*;
import com.stockquest.aprendizaje.perfiles.Infrastructure.PerfilesController;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PerfilHttpTest {
    static final String TOKEN="test-service-token-at-least-32-characters";
    AnalizarPerfil agente;InformesPerfil informes;MockMvc mvc;
    @BeforeEach void setup() {
        agente=mock(AnalizarPerfil.class);informes=mock(InformesPerfil.class);
        var mapper=new ObjectMapper().registerModule(new JavaTimeModule());JsonHttp.configurar(mapper);
        mvc=MockMvcBuilders.standaloneSetup(new PerfilesController(agente,informes)).setControllerAdvice(new ErroresHttp())
            .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper)).addFilters(new FiltroServicio(TOKEN,mapper)).build();
    }
    @Test void consultaEscrituraYEventosRequierenCredencial()throws Exception {
        mvc.perform(get("/internal/profile-reports/s?userId=u")).andExpect(status().isUnauthorized());
        mvc.perform(get("/internal/profile-reports/events")).andExpect(status().isUnauthorized());
        mvc.perform(post("/internal/profile-reports/s").contentType("application/json").content("{\"userId\":\"u\",\"indicators\":{}}")).andExpect(status().isUnauthorized());
        verifyNoInteractions(agente,informes);
    }
    @Test void admiteSoloContratoYCursorAcotado()throws Exception {
        mvc.perform(post("/internal/profile-reports/s").header("X-StockQuest-Service-Token",TOKEN).contentType("application/json").content("{\"userId\":\"u\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/internal/profile-reports/s").header("X-StockQuest-Service-Token",TOKEN).contentType("application/json").content("{\"userId\":\"u\",\"indicators\":{},\"profile\":\"Apto\"}")).andExpect(status().isBadRequest());
        mvc.perform(get("/internal/profile-reports/events?limit=101").header("X-StockQuest-Service-Token",TOKEN)).andExpect(status().isBadRequest());
        verifyNoInteractions(agente,informes);
        mvc.perform(post("/internal/profile-reports/s").header("X-StockQuest-Service-Token",TOKEN).contentType("application/json").content("{\"userId\":\"u\",\"indicators\":{}}")).andExpect(status().isOk());
        verify(agente).ejecutar("u","s",java.util.Map.of(),"indicadores-internos-v1");
    }
}
