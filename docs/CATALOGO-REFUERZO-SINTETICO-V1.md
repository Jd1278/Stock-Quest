# Catálogo de refuerzo del segundo agente

Versión 1.0.1, 01/12/2026 (catálogo inicial del 30/11/2026). Alcance: ejercicio pedagógico íntegramente sintético. Aprendices, indicadores, informes y resultados de seguimiento serán ficticios y conservarán esa procedencia. No se requiere capturar datos reales para implementar esta demostración.

El archivo consumido por el planificador es [catalogo-refuerzo-sintetico.v1.json](../content/catalogo-refuerzo-sintetico.v1.json). Contiene 9 microlecciones referenciadas al catálogo original, 9 variantes nuevas de reevaluación, 2 escenarios, 3 plantillas por perfil y 3 reglas temáticas. El segundo agente ya está implementado: véase [contrato de planificación](../contracts/refuerzo-sintetico-v1.md). La interfaz de ejecución de actividades sigue pendiente. Las referencias a futuro planificador del diseño original que aparecen más abajo describen el comportamiento ahora implementado.

## Actividades

Cada microlección conserva su texto y pregunta originales, sin modificarlos. Se propone una secuencia de 5 minutos de lectura, 4 de práctica guiada y 3 de reevaluación: **12 minutos estimados**, no medidos. La nueva pregunta tiene tres opciones, una solución y una explicación internas para el evaluador.

| ID del catálogo | Microlección existente | Objetivo observable | Variante sintética nueva |
|---|---|---|---|
| refuerzo-inventarios | El inventario tiene una misión | Calcular cobertura durante el plazo | Demanda de 12 unidades/día y plazo de 4 días |
| refuerzo-recepcion | Una recepción bien hecha | Reconocer y documentar diferencias | Documento de 80 unidades y recepción de 77 |
| refuerzo-almacenamiento | Un lugar para cada producto | Diferenciar FEFO de orden de llegada | Lotes con vencimiento en agosto y septiembre |
| refuerzo-abastecimiento | Pedir a tiempo cambia el resultado | Calcular cuándo reponer | Demanda 18/día, plazo 3 días y protección 12 |
| refuerzo-proteccion | Un colchón frente a la incertidumbre | Distinguir reserva de consumo esperado | Consumo esperado 45 y reserva 9 |
| refuerzo-costos | El costo no termina en la compra | Calcular costo de almacenamiento | 30 unidades, 2 días y tarifa de $20 |
| refuerzo-entregas | La reposición no es instantánea | Identificar el día de recepción | Pedido el día 2 con plazo de 3 días |
| refuerzo-logistica | Cada operación es parte de una cadena | Calcular nivel de servicio | 144 unidades atendidas de 180 demandadas |
| refuerzo-seguridad | Una operación segura también es eficiente | Priorizar una decisión segura en un caso ficticio | Gestión de una salida obstruida |

Recepción, almacenamiento y seguridad quedan disponibles para selección manual o evidencia temática explícita. El informe actual de Weka no demuestra dificultades específicas en esos temas; el planificador no debe asignarlas únicamente por la etiqueta Exceso_Confianza o Bloqueo_Cognitivo.

La reevaluación se supera al acertar su única pregunta. Eso comprueba el ejercicio, no acredita dominio del tema ni un cambio de perfil. Los criterios de explicación son orientativos: esta versión no incluye un evaluador automático de respuestas abiertas. Una repetición debe identificarse como tal, porque el aprendiz simulado ya pudo ver la solución.

## Escenarios

| ID del catálogo | Escenario | Parámetros existentes | Tiempo orientativo |
|---|---|---|---:|
| practica-1 | Tu primer turno de bodega | 7 días, entrega en 2 días | 15 min |
| practica-2 | Demanda en temporada alta | 10 días, entrega en 3 días | 20 min |

La primera práctica requiere inventarios, abastecimiento y entregas. La segunda requiere abastecimiento, protección, costos y entregas, además de completar la primera práctica. Se registra finalización y resultado; no se fija un umbral de éxito inventado para estos escenarios.

Comparar resultados solamente bajo el mismo escenario y condiciones. Usar servicio por unidades, beneficio y días con demanda perdida como magnitudes distintas. No convertir automáticamente las partidas de 7 o 10 días en entradas del clasificador entrenado con sesiones sintéticas de 14 días. El catálogo no reentrena ni reclasifica al aprendiz.

## Rutas propuestas por perfil

| Perfil del informe sintético | Selección predeterminada | Método |
|---|---|---|
| Bloqueo_Cognitivo | Inventarios → entregas → abastecimiento → practica-1 | Descomponer datos, resolver con ayuda y probar una variante sin ayuda. No exigir rapidez como indicador de éxito. |
| Exceso_Confianza | Abastecimiento → costos → protección → practica-1 | Predecir el resultado, comprobar supuestos, justificar y contrastar con el resultado obtenido. |
| Apto | Logística → practica-2 | Consolidar y explorar mayor dificultad, siempre que se cumplan los prerrequisitos. |

Las rutas son propuestas didácticas, no intervenciones de eficacia demostrada. Un plan queda como `PROPUESTA_PEDAGOGICA_SINTETICA`. La revisión docente puede representarse con un rol ficticio; no se afirma aprobación real ni se altera el campo requiresTeacherReview del informe original.

## Selección según indicadores

El perfil determina la forma de practicar. Los indicadores ayudan a elegir los temas. Las tres reglas son explícitas y convencionales para el ejercicio:

| Prioridad | Condición del fixture | Actividades candidatas |
|---:|---|---|
| 30 | tasa_acierto_conceptual < 0,60 | Inventarios |
| 20 | quiebres_stock_generados > 0 | Entregas y abastecimiento |
| 10 | sobrecosto_almacenamiento > 0 | Costos y protección |

El 0,60 no es un umbral aprendido ni validado. Un costo positivo no demuestra por sí mismo una decisión incorrecta: aquí activa una oportunidad de práctica. Ninguna regla redefine la clase de Weka ni atribuye una causa psicológica.

Orden de planificación especificado: validar procedencia sintética y estado del informe; evaluar reglas por prioridad; eliminar duplicados; completar con la plantilla del perfil; limitar a 3 microlecciones y 1 escenario; comprobar prerrequisitos; aplicar el método del perfil. Si varias reglas exceden el límite, las actividades restantes se registran como recomendaciones diferidas. Un indicador ausente no se sustituye por cero.

Ejemplo de especificación: para un informe clasificado con perfil Exceso_Confianza, acierto 0,50, dos días con quiebres y sobrecosto positivo, el orden temático resultaría inventarios, entregas y abastecimiento. Costos y protección quedarían diferidos por el límite. Se aplicaría el método de comprobación previo a la decisión, propio del perfil. Este ejemplo describe el comportamiento esperado del futuro planificador; no es un plan ya ejecutado.

## Prerrequisitos e integración

La aplicación desbloquea sus lecciones secuencialmente. El catálogo registra todas las lecciones precedentes como requisitos de acceso. Una ruta de refuerzo no cambia ese orden ni permite saltarlo. Si faltan requisitos, el plan debe quedar `PENDIENTE_PRERREQUISITOS` y enumerarlos. El tiempo estimado del plan no incluye esos requisitos ni repeticiones.

Para probar la demostración se pueden construir fixtures de progreso sintético con requisitos cumplidos y otros con requisitos pendientes, claramente etiquetados. No se deben dar por satisfechos de forma silenciosa ni modificar el progreso operativo.

Los IDs `refuerzo-*` y `practica-*` pertenecen a este catálogo. No son IDs de PostgreSQL. `scripts/local-java.cjs` crea IDs al cargar contenidos y también descarta el ID de origen de los escenarios. El futuro agente necesita un mapeo explícito hacia los recursos cargados o hacia un catálogo de fixtures, con detección de referencias ausentes o ambiguas.

Los informes actuales no llevan una bandera synthetic. El futuro consumidor deberá comprobar la procedencia de fixtures o usar un sobre sintético verificado. El nombre del modelo no basta para determinar que los datos de entrada son ficticios. Un informe `DATOS_INSUFICIENTES` produce `PENDIENTE_INFORMACION`, sin plan correctivo.

Las respuestas correctas y explicaciones del JSON son material interno. No servir este archivo completo al aprendiz; construir un DTO sin soluciones hasta que haya contestado.

## Seguimiento sintético

Registrar por separado línea base, plan, respuestas y seguimiento, junto con IDs, versiones, intentos y procedencia. Si se generan valores posteriores, conservar sus parámetros de generación. No forzar una mejora ni presentarla como evidencia de eficacia. Acertar una variante o terminar una práctica no cambia automáticamente el perfil del primer agente.

## Generación y comprobaciones

```powershell
node scripts/generar-catalogo-refuerzo.cjs
```

El comando regenera únicamente el JSON de refuerzo y verifica referencias a las lecciones fuente, unicidad de IDs, referencias de reglas/plantillas/prerrequisitos, índices de respuesta y que las variantes no repitan literalmente las preguntas originales. El hash SHA-256 de `content/stockquest.json` permite detectar cambios en la fuente. No consulta ni escribe bases de datos y no ejecuta el futuro agente.

Se comprobaron también los cálculos de las variantes: 12×4=48; 80−77=3; 18×3+12=66; 45+9=54; 30×2×20=1.200; 2+3=5; 144/180=80%. La validez del JSON y sus referencias no equivale a validación pedagógica empírica.
