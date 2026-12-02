# Segundo agente — entrega de verificación

Fecha: 01/12/2026. Todos los datos de esta demostración son sintéticos.

- `ejemplo-informe-y-plan.json`: resultado obtenido ejecutando Weka y ambos agentes sobre PostgreSQL. Incluye el informe clasificado, el plan inicial pendiente de información y el plan generado tras completar los indicadores del fixture.
- `verificacion.json`: resumen de las 75 pruebas aprobadas, agrupadas por suite (46 unitarias/HTTP/arquitectura y 29 de integración).

En el ejemplo, Weka clasifica la sesión ficticia como `Bloqueo_Cognitivo`. El segundo agente aplica las reglas del catálogo y propone inventarios, tiempos de entrega, abastecimiento y la práctica inicial: 51 minutos estimados, excluidos prerrequisitos y repeticiones. El contexto de prueba declara todos los prerrequisitos cumplidos; por eso el estado es `PROPUESTA_PEDAGOGICA_SINTETICA`. No se realizaron actividades ni se simuló una mejora posterior como si fuera observada.

El plan conserva el ID y revisión 2 del informe original, la versión 1.0.1 y hash del catálogo, así como el identificador del fixture. Los IDs son de prueba y sus registros se eliminaron al finalizar las pruebas; este archivo conserva la evidencia.

Para repetir la demostración desde la raíz del repositorio:

```powershell
.\scripts\test-learning-docker.ps1
```

El ejemplo actualizado se genera en `services/aprendizaje-evaluacion/target/demo-agentes-sinteticos.json`; la copia de esta carpeta no se reemplaza automáticamente. Ver [contrato y funcionamiento](../../contracts/refuerzo-sintetico-v1.md).
