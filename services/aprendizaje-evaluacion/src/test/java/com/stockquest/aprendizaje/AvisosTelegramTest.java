package com.stockquest.aprendizaje;
import com.stockquest.aprendizaje.laboratorio.Infrastructure.AvisosTelegram;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AvisosTelegramTest {
 @Test void avisoSoloIncluyeTextoGenericoYEnlace(){var message=AvisosTelegram.mensaje("123","https://stockquest.example","session-fixture");assertEquals("123",message.get("chat_id"));assertEquals("Stock-Quest: tienes un nuevo informe sintético para consultar.\nhttps://stockquest.example/agentes?sesion=session-fixture",message.get("text"));assertEquals(3,message.size());}
 @Test void rechazaGruposYConfiguracionInseguraSinEnviar(){var jdbc=mock(JdbcTemplate.class);var mapper=new ObjectMapper();String token="123:"+"x".repeat(30);
  assertThrows(IllegalArgumentException.class,()->new AvisosTelegram(jdbc,mapper,token,"-123","owner","https://stockquest.example"));
  assertThrows(IllegalArgumentException.class,()->new AvisosTelegram(jdbc,mapper,token,"123","owner","http://stockquest.example"));
  assertThrows(IllegalArgumentException.class,()->new AvisosTelegram(jdbc,mapper,"","123","owner","https://stockquest.example"));verifyNoInteractions(jdbc);
 }
}
