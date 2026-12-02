# Segundo agente: planificación de refuerzo sintético

Implementado y verificado el **01/12/2026** en la capacidad `refuerzo` de aprendizaje-evaluacion. Usa el catálogo `content/catalogo-refuerzo-sintetico.v1.json`, empaquetado por Maven desde una única fuente. Es un planificador determinista basado en objetivos, reglas y plantillas; no requiere LLM ni servicios externos.

## Flujo implementado

1. El primer agente guarda su informe y publica una revisión durable de `InformePerfilGenerado`.
2. Un productor interno autenticado registra un contexto de demostración para la sesión: `synthetic=true`, identificador `synth-*` y actividades ya completadas en el fixture.
3. Al registrar el contexto, el segundo agente consulta el informe guardado por el primero y genera inmediatamente un plan. El cliente no proporciona ni modifica la clasificación.
4. Un consumidor programado cada 2 segundos lee nuevas revisiones desde PostgreSQL y genera planes para los contextos sintéticos registrados. Es comunicación interna mediante el registro de eventos, sin correo ni intermediarios externos.
5. Cada plan conserva informe/revisión, versión y hash del catálogo, contexto sintético, objetivo, método, actividades, duración estimada y prerrequisitos pendientes.

La procedencia sintética es una declaración explícita de un productor de confianza, no una deducción basada en el nombre del modelo. La demostración no requiere capturar datos reales. Los eventos sin contexto se omiten; si se registra posteriormente un contexto, se recupera el informe vigente. Así no se crean planes indiscriminadamente para sesiones no incluidas en el ejercicio.

## Rutas internas protegidas

Exigen `X-StockQuest-Service-Token` con el valor de `LEARNING_SERVICE_TOKEN`. No se añadieron rutas públicas al gateway ni una pantalla. El servicio que use estas rutas debe controlar sus permisos y mantener el token fuera del navegador.

### POST /internal/reinforcement-plans/{simulationId}

```json
{
  "userId": "usuario-del-fixture",
  "fixtureId": "synth-demostracion-001",
  "synthetic": true,
  "completedActivities": []
}
```

La sesión debe tener un informe del primer agente asociado a ese usuario. Se aceptan únicamente IDs del catálogo en `completedActivities`; se trata de progreso ficticio, sin modificar tablas de progreso operativo. Un contexto con todos los requisitos cumplidos puede usarse para probar una propuesta habilitada; uno vacío permite comprobar los bloqueos. No se presupone que los requisitos estén cumplidos.

Un fixture es inmutable. Repetir la misma solicitud devuelve el mismo plan si no cambió el informe ni el catálogo. Reutilizar `fixtureId` con otro usuario, sesión o progreso produce 409. Para representar un nuevo progreso sintético, usar otro fixtureId. Una repetición de un fixture anterior devuelve su plan histórico y no vuelve a convertirlo en el contexto activo; el activo es el último contexto insertado para la sesión.

Otros errores: 400 para sintético=false, campos desconocidos, IDs inválidos o actividades inexistentes; 401 sin credencial válida; 404 sin informe correspondiente al usuario y sesión. No se admiten `profile`, `scores` ni informes proporcionados por el cliente.

### GET /internal/reinforcement-plans/{simulationId}?userId=...

Devuelve el plan del contexto sintético activo, modelo actual, revisión actual del informe y catálogo actual. Si el consumidor todavía no procesó una revisión, devuelve 404; no presenta un plan antiguo como si estuviera actualizado. El POST también permite generar la revisión vigente inmediatamente. Para un cambio de versión del catálogo sin eventos nuevos, repetir POST con el contexto permite generar un plan bajo la nueva versión.

## Estados y reglas

| Estado | Comportamiento |
|---|---|
| PENDIENTE_INFORMACION | El informe no contiene datos suficientes: sin actividades correctivas, perfil del plan nulo y duración 0. |
| PENDIENTE_PRERREQUISITOS | Se propone una ruta y se enumeran los requisitos no completados en el fixture. No se desbloquean lecciones. |
| PROPUESTA_PEDAGOGICA_SINTETICA | La propuesta tiene requisitos satisfechos según el contexto ficticio; no significa aprobación docente ni intervención aplicada. |

Se evalúan las reglas del catálogo por prioridad, se eliminan actividades repetidas y se completa con la plantilla del perfil. Se incluyen como máximo 3 microlecciones y 1 escenario. Las candidatas fuera del límite quedan en `deferredActivities`. `matchedRules` explica qué condiciones seleccionaron los temas; sus fundamentos están en el catálogo. Los indicadores ausentes no se convierten a cero.

Las actividades incluyen objetivos, método del perfil, preguntas y opciones, y referencia al contenido fuente. Se excluyen las soluciones, explicaciones de respuesta y criterios con respuestas incrustadas. No se sirve el JSON interno completo al aprendiz. El plan señala cómo reevaluar, pero no implementa todavía calificación, registro de respuestas ni una interfaz de ejecución.

La duración excluye requisitos previos y repeticiones. La comprobación de requisitos se hace contra el snapshot declarado: no se declara una actividad completada solo por estar seleccionada en el plan. Una mejora no se genera automáticamente y el segundo agente no cambia el perfil del primero. Los escenarios de 7/10 días no se convierten automáticamente a indicadores del modelo de 14 días.

## Persistencia, versiones y recuperación

Migración `V4__planes_refuerzo_sinteticos.sql`:

- `learning_reinforcement_contexts`: contextos sintéticos inmutables, con orden de registro.
- `learning_reinforcement_plans`: planes inmutables, únicos por informe/revisión/catálogo/fixture.
- `learning_reinforcement_consumer`: cursor durable del consumidor.

Los planes y el avance del cursor se confirman en la misma transacción. Si se produce un fallo, ambos se revierten y el evento puede reintentarse. Un bloqueo por sesión evita planes duplicados con solicitudes concurrentes; el cursor se bloquea para impedir consumo simultáneo del mismo lote. Se conserva el historial; no se sobrescriben planes anteriores.

La versión del catálogo debe incrementarse si cambia su contenido: se comprueba su SHA-256 contra un plan existente para detectar cambios sin versionar. La versión 1.0.1 actualiza metadatos de implementación respecto de 1.0.0, conservando las reglas y actividades.

`LEARNING_REINFORCEMENT_ENABLED=true` habilita el consumidor (valor predeterminado). `LEARNING_REINFORCEMENT_POLL_MS=2000` establece el intervalo. Deshabilitar el consumidor no deshabilita el POST interno. El registro explícito del contexto sintético es el requisito para que un informe produzca un plan automático.

## Verificación y ejemplo reproducible

Resultado final del 01/12/2026: **75 pruebas aprobadas** (46 unitarias/HTTP/arquitectura y 29 de integración), sin fallos, errores ni omisiones; Maven terminó con `BUILD SUCCESS`. La migración V4 se ejecutó en PostgreSQL 16.16 y el paquete contiene el catálogo 1.0.1. El inventario estructural del contrato público continúa pasando sin añadir rutas públicas.

Desde la raíz, con Docker Desktop iniciado:

```powershell
.\scripts\test-learning-docker.ps1
```

Las pruebas usan exclusivamente `stockquest_test_learning` en PostgreSQL Docker, puerto 55432. Incluyen el arranque real del servicio en un puerto temporal, recepción HTTP del evento de simulación, primer informe, registro del contexto, enriquecimiento de indicadores y generación automática del plan por el consumidor programado. El servidor temporal se cierra al terminar.

Además se comprueban los tres perfiles, selección por reglas, límites, prerrequisitos, informes incompletos, protección de rutas, ocultación de soluciones, solicitudes concurrentes, inmutabilidad de fixtures y rollback del cursor junto con los planes. Se mantienen las pruebas existentes del primer agente y del resto del servicio.

`RefuerzoPersistenciaIT` genera `services/aprendizaje-evaluacion/target/demo-agentes-sinteticos.json` con el informe Weka real del fixture y los planes antes/después de completar los indicadores. Es una ejecución real del software sobre datos ficticios, no evidencia de aprendizaje real. Sus fixtures se eliminan de la base al finalizar. Se conserva una copia de entrega en `entregables/agentes-fase2-20261201/`.

No se desplegó el servicio ni se aplicó la migración a bases operativas. Para una demostración visual futura, falta una pantalla y un mapeo de las referencias del catálogo a actividades ejecutables; para generar y consultar planes sintéticos internos, no son requisitos pendientes.
