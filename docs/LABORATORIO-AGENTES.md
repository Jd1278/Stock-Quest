# Laboratorio pedagógico de agentes

Pantalla `/agentes`, disponible para **GESTOR_PEDAGOGICO**, con sesiones privadas por gestor. Todos los aprendices, indicadores, respuestas y seguimientos del laboratorio son sintéticos. Usa el clasificador Weka y el planificador implementados, no una clasificación simulada en la interfaz.

## Uso

1. Abre **Laboratorio de agentes** en el menú del gestor.
2. Escoge Apto, Bloqueo_Cognitivo o Exceso_Confianza y crea una sesión. La elección carga indicadores de un fixture; Weka determina el perfil.
3. Consulta el informe y sus puntuaciones. No son probabilidades calibradas ni diagnósticos psicológicos.
4. En **Plan y actividades**, lee las microlecciones y responde. El servidor corrige y guarda cada intento; una respuesta incorrecta permite repetir. Los prerrequisitos están explícitamente preparados como parte de la demostración, no cuentan como respuestas realizadas.
5. Ejecuta los días del escenario mediante pedidos enteros entre cero y su máximo. Se registran demanda, entradas, pedidos, faltantes, stock, servicio y resultado económico sintético. El resultado incluye la inversión inicial.
6. En **Seguimiento**, consulta el historial. Tras completar todas las actividades, declara los 15 indicadores de una nueva ejecución sintética y genera otro informe y plan.

La reevaluación conserva el informe anterior y enlaza ambas sesiones. No traduce automáticamente escenarios de 7/10 días a indicadores de entrenamiento de 14 días. Mantener los mismos indicadores puede conservar el mismo perfil: no se fabrica una mejora. Esta versión muestra comparación de perfiles e historial; no afirma eficacia pedagógica real.

## Demostración local aislada con Docker

Requisitos: Docker Desktop, JDK 21 y Node instalados; dependencias con `npm ci`. Desde la raíz:

```powershell
npm run build
.\scripts\test-learning-docker.ps1
.\scripts\dev-agents-lab.ps1
```

Abre `http://127.0.0.1:5184/agentes`. La terminal muestra `demo@stockquest.test` y una contraseña temporal aleatoria. Después del inicio de sesión, entra a **Laboratorio de agentes** en el menú. Espera a que Java termine de iniciar.

La demostración enlaza una identidad ficticia local con los agentes Java reales y la base exclusiva `stockquest_test_learning`, puerto 55432. Solo escucha en loopback: web 5184, gateway 15300, aprendizaje 15320, identidad sintética 15330. No conecta la identidad de producción. Otros módulos y el servicio de simulación general no forman parte de esta demostración. No publicar este lanzador en internet.

`Ctrl+C` detiene los procesos web/Java/gateway. Los registros quedan en `.stockquest-local/agents-demo/` (ignorado por Git). Docker permanece disponible para repetir pruebas; `scripts/test-learning-docker.ps1 -Stop` lo detiene. La base de prueba usa almacenamiento efímero: detener/recrear el contenedor puede perder las sesiones. La aplicación normal persiste los datos en su PostgreSQL configurado.

## API y persistencia

El gateway expone estas operaciones autenticadas, todas para gestor:

| Método | Ruta bajo `/api/admin/agents/sessions` | Función |
|---|---|---|
| GET | `/` | Últimas 100 sesiones propias |
| POST | `/` | Crear con `seed` y `requestId` UUID |
| GET | `/{id}` | Informe, plan, contenido e historial |
| POST | `/{id}/answers` | `planId`, `activityId`, `answer`, `requestId` |
| POST | `/{id}/decisions` | `planId`, `activityId`, `day` desde 0, `quantity`, `requestId` |
| POST | `/{id}/reevaluations` | Los 15 `indicators` y `requestId` |

Servicio interno: mismas rutas bajo `/internal/admin/agents/sessions`, con bearer e `X-StockQuest-Service-Token`. El servicio vuelve a validar rol y propietario. Respuestas no incluyen soluciones antes del intento. Se rechazan planes ajenos, días obsoletos, repeticiones de actividades ya aprobadas e identificadores reutilizados con otro contenido. Transacciones y bloqueos serializan los cambios; el mismo `requestId` devuelve el resultado previo.

V5 incorpora `learning_agent_lab_sessions` y `learning_agent_lab_actions`; V6, `learning_agent_notifications`. Flyway aplica las migraciones al iniciar aprendizaje. No alterar migraciones después de aplicarlas en entornos compartidos.

## Telegram personal: preparado, desactivado

No se han enviado mensajes reales ni configurado credenciales. El lanzador de demostración fuerza Telegram desactivado. Para activarlo en el servicio normal:

1. Crea tu bot con [BotFather](https://core.telegram.org/bots/features#botfather) y abre una conversación privada con él.
2. Configura localmente las variables de entorno del proceso de aprendizaje. No pegues el token en el chat ni lo guardes en Git:

```dotenv
LEARNING_TELEGRAM_ENABLED=true
LEARNING_TELEGRAM_BOT_TOKEN=<token privado de tu bot>
LEARNING_TELEGRAM_CHAT_ID=<id numérico positivo de tu chat personal>
LEARNING_TELEGRAM_OWNER_ID=<id de tu gestor pedagógico>
LEARNING_TELEGRAM_APP_URL=https://tu-aplicacion.example
```

3. Reinicia aprendizaje. La URL debe ser accesible desde el celular; un enlace a localhost apunta al propio teléfono. La consulta sigue requiriendo autenticación.
4. Crea una sesión o reevaluación con el gestor configurado. Solo los nuevos informes de ese gestor generan avisos mientras la opción esté habilitada. No se notifican respuestas, decisiones ni informes históricos creados cuando estaba desactivada.

El adaptador usa [Telegram Bot API / sendMessage](https://core.telegram.org/bots/api#sendmessage). Envía únicamente: **«Stock-Quest: tienes un nuevo informe sintético para consultar.»** y el enlace de consulta. No adjunta perfil, indicadores, respuestas ni nombre del aprendiz. Rechaza destinos de grupo.

La cola se confirma en la misma transacción que la sesión/informe/plan. El trabajador reclama un aviso cada 15 segundos; espera cinco minutos entre intentos y limita a seis. Un fallo de Telegram no impide consultar el informe. `sent_at`, `attempts` y `last_status` permiten revisar la entrega en `learning_agent_notifications`; nunca se registra el token ni la respuesta remota. Si Telegram acepta el mensaje y se pierde la confirmación de red, un reintento podría duplicarlo: no se promete entrega exactamente una vez. Los avisos pendientes permanecen al desactivar el canal y podrán reintentarse al reactivarlo.

Las pruebas locales cubren el formato genérico y el rechazo de configuración inválida; la entrega real al celular requiere configurar tu bot y hacer una prueba personal posterior.
