# Agente analista de perfiles — contrato interno v1

Implementado el 30/11/2026 en `services/aprendizaje-evaluacion/perfiles`. Es un agente activado por eventos, con clasificador J48 y reglas de calidad. No usa un LLM ni reentrena durante las solicitudes. Se ejecuta al recibir o reintentar `SimulacionFinalizada` y admite enriquecimiento posterior desde un productor interno de indicadores.

## Estado y alcance

- El motor de clasificación funciona con el modelo empaquetado de la fase 1, verificado por SHA-256 antes de deserializarlo. Se carga una vez al iniciar el servicio. Las llamadas al clasificador se sincronizan porque Weka mantiene estado mutable.
- El evento v1 de simulación contiene score, profit y serviceRate, pero no los 15 predictores. Por eso produce `DATOS_INSUFICIENTES`, perfil nulo y lista explícita de faltantes. No se sustituyen variables ni se ejecuta el modelo sobre una sesión vacía.
- Una solicitud interna con los indicadores completos produce `CLASIFICADO`, distribución por clase y revisión docente obligatoria. Los indicadores observados no se presentan como explicación causal de la decisión del árbol.
- No hay todavía captura automática de todos los indicadores, panel docente ni correo. El segundo agente ya consume las revisiones de los informes para contextos sintéticos registrados: véase [refuerzo-sintetico-v1.md](refuerzo-sintetico-v1.md). La demostración pedagógica usa fixtures sintéticos, por lo que no depende de mediciones reales. No se afirma entrega a destinatarios externos.
- No se modificó la versión del evento de simulación ni el contrato público del gateway. No exponer estas rutas en el proxy del frontend. Para una futura pantalla, añadir una ruta del gateway que compruebe rol y pertenencia al grupo antes de consultar aprendizaje.
- La migración V3 se aplicará al iniciar el servicio con Flyway. No se reinició ni migró la base operativa durante este trabajo.

## Fuente de los indicadores

El dataset sintético no es una extracción directa de las tablas operativas. La equivalencia de mediciones sigue pendiente:

| Campos del modelo | Evidencia actual / trabajo necesario |
|---|---|
| nivel_experiencia_previa | Añadir una medición explícita; no inferir de XP. |
| horas_capacitacion_teorica, tiempo_lectura_contenido_seg | No disponibles en el evento. Registrar tiempo activo con una definición de pausas; duración estimada de lección no equivale a tiempo observado. |
| modulos_completados | Existe progreso por lección; acordar el criterio y capturar el valor al terminar la sesión, evitando usar progreso posterior. |
| puntaje_evaluacion_teorica, intentos_quiz, tasa_acierto_conceptual | Existen intentos de desafíos con score y fecha. Definir la evaluación y ventana: no equiparar automáticamente un desafío al instrumento sintético de 20 preguntas. |
| tiempo_decision_critica_seg, frecuencia_consulta_pistas, cambios_orden_antes_confirmar | `Partida` guarda cantidades confirmadas por día, no estos eventos de interacción. Instrumentar UI y persistencia. |
| variacion_stock_seguridad_pct, nivel_riesgo_asumido | Requieren definición medible y captura; no derivarlos arbitrariamente de rapidez o beneficio. |
| costo_operativo_resultante, quiebres_stock_generados, sobrecosto_almacenamiento | El motor tiene un timeline de costos, stock y demanda perdida. Acordar fórmulas y escenario; quiebres son días con demanda no atendida, no unidades perdidas. No llegan en el evento v1. |

El siguiente paso de integración es producir un snapshot por sesión con estas definiciones y la misma escala que el modelo. Hasta entonces la ruta interna permite pruebas controladas, no predicciones reales completas de manera automática.

## API interna

Todas las rutas exigen `X-StockQuest-Service-Token`, usando `LEARNING_SERVICE_TOKEN` (mínimo 32 caracteres). El token identifica un servicio de confianza y tiene acceso global: nunca entregarlo a navegadores o aprendices. El productor debe estar autorizado para el aprendiz. La API además exige que simulationId y userId coincidan con una sesión finalizada del inbox de aprendizaje.

### POST /internal/profile-reports/{simulationId}

```json
{
  "userId": "identificador-real-de-la-sesion",
  "indicators": {
    "nivel_experiencia_previa": "Avanzado",
    "horas_capacitacion_teorica": 12.4,
    "modulos_completados": 6,
    "puntaje_evaluacion_teorica": 75,
    "intentos_quiz": 3,
    "tiempo_lectura_contenido_seg": 816,
    "tasa_acierto_conceptual": 0.5,
    "tiempo_decision_critica_seg": 722.65,
    "variacion_stock_seguridad_pct": -53.12,
    "frecuencia_consulta_pistas": 7,
    "cambios_orden_antes_confirmar": 8,
    "costo_operativo_resultante": 7643.6,
    "quiebres_stock_generados": 3,
    "sobrecosto_almacenamiento": 21.2,
    "nivel_riesgo_asumido": "Bajo"
  }
}
```

Es un ejemplo sintético; no enviarlo como mediciones reales. Respuesta 200 con informe. Campos omitidos o null se registran como faltantes. Datos de tipo/rango incorrecto y claves desconocidas producen 400; sesión desconocida o ajena, 404; modificación de indicadores previamente aceptados, 409. No se acepta una clase enviada por el consumidor.

Validación del contrato sintético: experiencia {Principiante, Intermedio, Avanzado}; riesgo {Bajo, Medio, Alto}; horas >=0; módulos enteros 0–9; puntaje 0–100; intentos enteros 1–8; lectura 60–2.400 s; acierto 0–1; decisión 3–1.200 s; variación -80–180%; pistas y cambios enteros 0–25; costos y sobrecostos >=0; quiebres enteros 0–14. Se rechazan números no finitos y strings numéricos. Estos límites deben revisarse con el escenario real antes de ampliar su uso.

### GET /internal/profile-reports/{simulationId}?userId=...

Devuelve el informe vigente del modelo actual para esa sesión y usuario, o 404. El informe incluye `id`, `revision`, `userId`, `simulationId`, `generatedAt`, `modelVersion`, `modelSha256`, `status`, `profile`, `scores`, `indicators`, `missingIndicators`, `source`, `requiresTeacherReview` y `explanation`.

`profile` describe la sesión, no una identidad permanente. `scores` conserva las tres salidas Weka; no son probabilidades calibradas ni certeza diagnóstica. `requiresTeacherReview` es siempre true. No se asigna refuerzo ni se marca una revisión como aprobada automáticamente.

### GET /internal/profile-reports/events?after=0&limit=50

Lista hasta 100 elementos `{cursor, type: "InformePerfilGenerado", report}` ordenados por cursor. El segundo agente deberá guardar su cursor después de procesar y deduplicar por `(report.id, report.revision)`. Los informes insuficientes no deben generar un plan correctivo; esperan información adicional. Este endpoint no confirma ni elimina eventos.

## Persistencia y reintentos

`learning_profile_reports` conserva un informe vigente por sesión/modelo. `learning_profile_events` conserva snapshots inmutables de sus revisiones. Ambas escrituras comparten transacción; un fallo revierte también la recepción del evento original, permitiendo reintento.

Un reintento idéntico devuelve el mismo informe y no publica otra revisión. Una sesión incompleta admite completar campos sin cambiar valores existentes; conserva su ID e incrementa revisión. Un evento vacío posterior no degrada un informe completo. Cambiar observaciones ya aceptadas requiere un futuro flujo explícito de corrección, no sobrescritura silenciosa.

Un bloqueo transaccional por sesión serializa las escrituras concurrentes. Un bloqueo global breve al publicar serializa la asignación de cursores hasta commit, evitando que un consumidor adelante el cursor y omita una transacción que confirme después. Este mecanismo es adecuado para el MVP; no es un broker distribuido.

## Modelo, pruebas y operación

Artefactos empaquetados en `src/main/resources/models/perfil-v1/`: modelo de 65.310 bytes y cabecera. Versión lógica `j48-perfil-sintetico-20261130-v1`, Weka 3.8.6. SHA-256 del modelo: `5f6571cb218a405e6b3ce4ea0ee634fbd2de043fd115c6723bbf96cf6e755a82`. Se excluyen los IDs antes de clasificar y se oculta la clase de entrada. Reemplazar el modelo requiere actualizar artefactos, versión, hash y fixtures; la API no permite cargar modelos externos.

Pruebas ejecutadas: 36 pruebas unitarias/HTTP/arquitectura del servicio aprobadas, incluidas 7 nuevas. Cubren datos incompletos, clasificación, reintentos, conflictos, autorización interna y tres casos de referencia de Weka con comparación de distribuciones a tolerancia 1e-12. El 30/11/2026 se ejecutaron además 25 pruebas de integración sobre PostgreSQL 16.16 en Docker, incluidas las 2 de `PerfilesPersistenciaIT` sobre concurrencia, publicación y rollback. Todas pasaron: 61 pruebas, BUILD SUCCESS. Véase [entorno y evidencia](../docs/AGENTE-ENTORNO-DOCKER-20261130.md).

Desde `services/aprendizaje-evaluacion`, con JDK 21:

```powershell
.\mvnw.cmd test
.\mvnw.cmd package
# Solo contra la base exclusiva configurada con SQ_LEARNING_TEST_*:
.\mvnw.cmd -Ppostgres-it verify
```

La prueba PostgreSQL reutiliza la protección de nombres `stockquest_test_learning` o `sq_test_learning_*` de las pruebas existentes. Nunca usar una base de aplicación para estas comprobaciones. La persistencia ya se verificó en Docker; la interfaz visual y la activación operativa siguen pendientes del mapeo/captura de indicadores.
