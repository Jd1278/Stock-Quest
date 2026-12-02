# Fase 1: revisión del clasificador para los agentes

Fecha: 30/11/2026. Alcance ejecutado: revisión, nuevas particiones independientes, entrenamiento J48, evaluación reservada y verificación de recarga. No se desplegó el modelo ni se implementaron los agentes. Los archivos originales permanecen intactos, comprobado mediante hashes.

## Dictamen

El conjunto histórico de prueba no permite evaluación independiente: sus 15.466 registros aparecen en entrenamiento. Se generó un nuevo modelo separado, apto para iniciar la integración técnica experimental. La aceptación educativa y los umbrales de revisión docente siguen pendientes; los datos son sintéticos.

## Resultado de la corrección

Se asignaron usuarios completos mediante orden determinista SHA-256 y semilla registrada, con proporción 60/20/20. Se excluyeron 3.333 duplicados exactos, sin descartar las filas con anomalías restantes. Se conservaron 96.667 sesiones distintas.

| Partición | Usuarios | Sesiones |
|---|---:|---:|
| Entrenamiento | 3.000 | 58.001 |
| Validación | 1.000 | 19.343 |
| Prueba | 1.000 | 19.323 |

La verificación independiente encontró cero usuarios, simulaciones y registros compartidos en los tres pares de particiones. El manifiesto conserva la procedencia de cada fila y las exclusiones por duplicación.

Se compararon J48 con mínimo de 2, 20 y 100 instancias por hoja, confianza 0,25 y suavizado Laplace. Se seleccionó mínimo 2 por macro-F1 de validación (0,994566), sin consultar las métricas del test para seleccionar. El modelo se entrenó solo con entrenamiento; no se volvió a ajustar con validación.

| Clase | Precisión | Recall | F1 |
|---|---:|---:|---:|
| Apto | 99,34% | 99,51% | 99,42% |
| Bloqueo_Cognitivo | 99,18% | 99,02% | 99,10% |
| Exceso_Confianza | 99,77% | 99,58% | 99,67% |

Exactitud de prueba: **99,4049%** (19.208 aciertos y 115 errores). Macro-F1: **0,993992**. Falsos avisos sobre Apto: **48/9.795 = 0,4900%**. La recarga del modelo reprodujo exactamente las distribuciones de las 19.323 predicciones, con clase ocultada durante inferencia. Las métricas se recalcularon independientemente desde el CSV de predicciones.

Estos resultados no demuestran superioridad causal sobre el modelo anterior: cambian particiones, limpieza y protocolo. Tampoco demuestran capacidad clínica, generalización a aprendices reales o eficacia de un plan de refuerzo. El generador condiciona varias señales a la clase, por lo que resultados altos son esperables en esta tarea sintética. No ajustar nuevas decisiones usando este test ya examinado.

## Modelo nuevo y entrada requerida

Artefacto: `evaluacion/perfil_aprendiz.model`, Weka 3.8.6, Java 21.0.11. Cabecera: `evaluacion/cabecera.arff`; ejemplo con clase desconocida: `evaluacion/ejemplo_inferencia.arff`. Es un FilteredClassifier con eliminación de IDs, limpieza e imputación incluidas. Tiene 15 predictores después de retirar los identificadores.

El adaptador `preparar.cjs` convierte el texto inválido ERROR_TIPO en ausente y exporta puntajes numéricos. Los demás valores numéricos fuera de rango permanecen en el ARFF para que los filtros guardados los invaliden e imputen. Reglas fijas: puntaje 0–100, tiempo de decisión 3–1.200 segundos, variación de stock -80–180 y costo no negativo. Los límites de tiempo y variación proceden del simulador; deben revisarse antes de aplicarlos a datos reales. La imputación se aprende únicamente del entrenamiento y queda serializada. No se usa el archivo de auditoría de inyección en la preparación ni el entrenamiento.

Para inferencia, suministrar los 18 campos de la nueva cabecera, con clase final `?`, orden nominal idéntico y puntaje numérico. No usar los antiguos ARFF de 20 campos ni volver a limpiar/imputar antes del modelo. El adaptador futuro deberá validar todos los campos y marcar datos incompletos; este experimento no establece una política automática de intervención ni un umbral de certeza.

## Evidencia ejecutada

| Comprobación | Resultado |
|---|---:|
| Filas del CSV original | 100.000 |
| Aprendices ficticios distintos | 5.000 |
| Apto | 49.779 |
| Bloqueo_Cognitivo | 25.248 |
| Exceso_Confianza | 24.973 |
| Duplicados excedentes en CSV | 3.333 |
| Filas con valores vacíos o ? | 3.334 |
| Filas de entrenamiento | 77.333 |
| Filas de prueba | 15.466 |
| Filas de prueba presentes en entrenamiento | 15.466 (100%) |
| Usuarios compartidos entre train/test | 4.839 |
| Simulaciones compartidas | 15.466 |

El script compara filas completas, normalizando representaciones numéricas, y comprueba también usuarios y simulaciones. No es una nueva ejecución de la auditoría estadística Python: no recalcula IQR, normalidad ni el inventario completo de errores inyectados.

El archivo `j48_resultados.txt` declara validación cruzada de diez pliegues. No demuestra desempeño en el test guardado ni en aprendices reales. La relación ARFF documenta que se tomó una muestra del 80% y después otra del 20% sobre aquella muestra: explica el subconjunto encontrado.

## Esquema y limpieza

- El CSV tiene 18 campos; los ARFF tienen los mismos 18 más `Outlier` y `ExtremeValue`.
- La clase objetivo es `clase_perfil_aprendiz`, con las tres categorías esperadas. En los ARFF no es la última columna: seleccionarla explícitamente como clase (posición 18, índice Java 17) al inspeccionar estos originales.
- `user_id` y `simulacion_id` están presentes como nominales. Conservarlos para trazabilidad y particionado; excluirlos de predictores.
- `puntaje_evaluacion_teorica` está declarado como string en los ARFF. Debe convertirse a número tras validar formato y rango, sin convertir códigos inválidos en categorías de aprendizaje.
- La relación registra imputación, eliminación de duplicados e IQR antes del muestreo. La preparación futura debe aprender imputaciones y cualquier límite estadístico exclusivamente con entrenamiento.
- Agregar banderas IQR no equivale a corregir o retirar registros. No descartar automáticamente tiempos largos: pueden representar precisamente el comportamiento que se quiere estudiar.
- El generador declara datos sintéticos y genera comportamientos condicionados por la clase. Una buena clasificación demuestra recuperación del patrón simulado, no validez psicológica ni eficacia pedagógica.
- Costos, quiebres y sobrecostos se conocen al finalizar la simulación. El primer agente clasificará sesiones terminadas; no se presenta como alerta anticipada.

## Modelo y trazabilidad

`j48.model` existe (7.565.446 bytes); su SHA-256 se registra en `auditoria.json`. No se ha deserializado: no se confirma su cabecera, filtros, versión Weka, procedencia ni correspondencia con el reporte. El inventario no basta para declarar el modelo listo para integración.

Los hashes actuales difieren de los guardados en la auditoría anterior. Para CSV y log, normalizar CRLF a LF reproduce los hashes anteriores; para los dos ARFF no. No se atribuye esa diferencia a una causa no comprobada. Las conclusiones sobre solapamiento proceden de la lectura actual, no de hashes o métricas históricas.

El comando Python no pudo ejecutarse porque su alias de WindowsApps no es accesible. Se resolvió usando Node.js y Java directamente desde `C:\Program Files\Java\jdk-21.0.11\bin\java.exe`, junto con Weka 3.8.6 y bounce.jar existentes en `.stockquest-local/analitica`. También existe una instalación Weka 3.8.7, que no se utilizó. El aviso de MTJ al iniciar no impidió el entrenamiento J48 ni las comprobaciones. En otro equipo se deben aportar las dependencias, ya que `.stockquest-local` está excluido de Git.

## Protocolo aplicado y pendientes de aceptación

1. Partir del CSV original y conservar los archivos históricos. Separar por usuario con semilla fija y manifiesto de pertenencia; propuesta: 60% de usuarios para entrenamiento, 20% para validación y 20% para prueba (3.000/1.000/1.000). Los porcentajes de filas pueden variar.
2. Comprobar cero usuarios, simulaciones y duplicados compartidos. Revisar presencia de las tres clases en cada conjunto. No usar la auditoría de inyección como predictor ni para reconstruir valores originales.
3. Definir reglas de formato/rango; corregir tipos y duplicados. Ajustar imputación y cualquier transformación estadística solo con entrenamiento. Guardar el preprocesamiento junto con el clasificador.
4. Entrenar J48 sin identificadores; seleccionar configuración y política de revisión únicamente en validación. No fijar umbrales educativos por conveniencia técnica: acordarlos con el docente.
5. Evaluar una vez en prueba reservada: matriz de confusión, precisión, recall y F1 por clase, macro-F1 y falsos avisos en Apto. Distinguir puntuación del modelo de probabilidad calibrada.
6. Serializar el flujo final con cabecera, versiones, parámetros, hashes y ejemplo de inferencia. Confirmar que cargarlo de nuevo reproduce las predicciones.

Criterio técnico comprobado: ausencia de solapamientos, ejecución del modelo y su preparación, recarga reproducible y métricas independientes documentadas. Pendientes de aceptación: criterios docentes explícitos, política de revisión y validación con datos reales. El siguiente desarrollo es el agente que consume sesiones e informa, conservando esa revisión.

## Reproducción

Desde la raíz del repositorio, con Node.js:

```powershell
node entregables/agentes-fase1-20261130/auditar.cjs
node entregables/agentes-fase1-20261130/auditar.cjs --strict
```

El primer comando genera `auditoria.json`. El modo estricto solicita salida 2 cuando existe solapamiento (el lanzador de comandos puede mostrar un estado genérico de fallo). El fallo en las particiones actuales es esperado y representa el hallazgo, no un error de lectura. El lector está limitado a los CSV y ARFF densos actuales, con una fila por línea; no es un parser ARFF universal.

Para reproducir la corrección (sobrescribe solo los resultados nuevos de esta carpeta):

```powershell
node entregables/agentes-fase1-20261130/preparar.cjs
& 'C:/Program Files/Java/jdk-21.0.11/bin/java.exe' -Xmx2g -cp '.stockquest-local/analitica/*' entregables/agentes-fase1-20261130/EntrenarAgentes.java entregables/agentes-fase1-20261130
node entregables/agentes-fase1-20261130/verificar.cjs
```

Para inferencia sin reentrenar:

```powershell
& 'C:/Program Files/Java/jdk-21.0.11/bin/java.exe' -cp '.stockquest-local/analitica/*' weka.classifiers.meta.FilteredClassifier -l entregables/agentes-fase1-20261130/evaluacion/perfil_aprendiz.model -T entregables/agentes-fase1-20261130/evaluacion/ejemplo_inferencia.arff -c last -p 0 -distribution
```

`auditoria.json` describe los originales; `particiones/resumen.json`, los conjuntos nuevos; `evaluacion/resumen.json`, el resultado del entrenamiento; `verificacion.json`, las comprobaciones independientes y hashes de los artefactos nuevos. Los hashes del binario pueden variar al regenerarlo; la comprobación de recarga verifica equivalencia exacta de predicciones dentro de la ejecución.
