package com.stockquest.aprendizaje;
import com.stockquest.aprendizaje.laboratorio.domain.DatosLaboratorio;
import com.stockquest.aprendizaje.laboratorio.domain.DatosLaboratorio.Escenario;
import com.stockquest.aprendizaje.domain.Fallo;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LaboratorioTest {
 @Test void pedidosLleganTrasPlazoYCostosIncluyenInventarioInicial(){
  var e=new Escenario(10,List.of(7,8),1,2,5,1,3,4,20);
  var s=DatosLaboratorio.simular(e,List.of(4,0));
  assertEquals(0,s.stock());assertEquals(14.0/15,s.serviceRate(),0.00001);assertEquals(32,s.profit());
  assertEquals(0,s.timeline().get(0).received());assertEquals(4,s.timeline().get(1).received());assertEquals(1,s.timeline().get(1).lost());
  assertThrows(Fallo.class,()->DatosLaboratorio.simular(e,List.of(-1)));assertThrows(Fallo.class,()->DatosLaboratorio.simular(e,List.of(21)));assertThrows(Fallo.class,()->DatosLaboratorio.simular(e,List.of(0,0,0)));
 }
}
