# Entorno Docker para verificar el agente de aprendizaje

Verificado el 30/11/2026. PostgreSQL 16.16 en Docker Desktop/WSL2, puerto exclusivo `127.0.0.1:55432`, base `stockquest_test_learning`. No se utilizan las bases operativas ni el puerto 5432 del host.

## Uso desde la raíz del proyecto

Requisitos: Docker Desktop iniciado en modo Linux, PowerShell en Windows y JDK 21. El script detecta JDK 21 bajo `C:\Program Files\Java` si JAVA_HOME no está definido. Para otra ubicación usar `-JavaHome 'ruta-del-jdk'`.

```powershell
# Crear/iniciar PostgreSQL y ejecutar todas las pruebas del servicio:
.\scripts\test-learning-docker.ps1

# Solo iniciar la base:
.\scripts\test-learning-docker.ps1 -StartOnly

# Detener y retirar únicamente el entorno de pruebas:
.\scripts\test-learning-docker.ps1 -Stop
```

La primera ejecución descarga la imagen y las dependencias Maven. La configuración está en `compose.learning-test.yaml`; el proyecto Docker se llama `stockquest-learning-test`. El contenedor permanece activo al terminar las pruebas para facilitar inspección y nuevas ejecuciones. No arranca automáticamente al iniciar Docker.

La base usa tmpfs: los datos son temporales y se pierden al detener o recrear el contenedor. Las siguientes pruebas vuelven a aplicar las migraciones. No guardar trabajo real allí. La contraseña aleatoria se conserva cifrada con DPAPI para el usuario Windows en `.stockquest-local/learning-test/password.dpapi`, excluida de Git. El script configura las variables de conexión solo durante su ejecución y restaura sus valores anteriores al terminar. No muestra la contraseña. Los administradores de Docker pueden inspeccionar las variables del contenedor, por lo que esa contraseña es exclusiva de pruebas.

Los tests se ejecutan en el host con Maven Wrapper; PostgreSQL se ejecuta dentro de Docker. Los paquetes Maven se guardan en `.stockquest-local/maven-repository` y la distribución Maven en `.stockquest-local/maven`.

## Resultado comprobado

| Comprobación | Resultado |
|---|---|
| Estado del contenedor | Healthy |
| Versión de PostgreSQL | 16.16 |
| Migraciones Flyway V1, V2 y V3 | Aplicadas correctamente en base vacía |
| Pruebas unitarias, HTTP y arquitectura | 36 aprobadas, 0 fallos |
| PerfilesPersistenciaIT | 2 aprobadas, 0 fallos |
| PersistenciaAprendizajeIT | 15 aprobadas, 0 fallos |
| ProgresoSnapshotsIT | 8 aprobadas, 0 fallos |
| Resultado Maven | BUILD SUCCESS |

Total: **61 pruebas aprobadas**, sin errores ni omisiones. Las pruebas del agente verificaron recepción repetida, enriquecimiento concurrente, conservación de un informe con dos revisiones, publicaciones sin duplicados y rollback de la transacción. Las pruebas limpian sus propios fixtures; las tablas y el historial de migraciones permanecen en la base mientras el contenedor siga activo.

Imagen ejecutada: `postgres:16-alpine`, digest `postgres@sha256:f2f98726820d0342055351c6e9d36e705f5bfffb3dd53ff556325114b08afb6d`. La etiqueta puede actualizarse en una descarga futura; el digest identifica la imagen de esta verificación.

Informes detallados generados por Maven:

- `services/aprendizaje-evaluacion/target/surefire-reports/`
- `services/aprendizaje-evaluacion/target/failsafe-reports/`

Los directorios target están excluidos de Git y se regeneran. Esta comprobación valida persistencia e integración técnica; no sustituye la captura de los 15 indicadores ni la validación pedagógica con aprendices reales. No se desplegó el servicio de aprendizaje ni se migraron bases operativas.
