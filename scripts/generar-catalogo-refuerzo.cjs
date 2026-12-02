// Catálogo pedagógico sintético: no modifica contenido base ni bases de datos.
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const assert = require('node:assert/strict');
const root = path.resolve(__dirname, '..');
const sourceBytes = fs.readFileSync(path.join(root, 'content/stockquest.json'));
const source = JSON.parse(sourceBytes);
// id, título fuente, objetivo, ejercicio nuevo, opciones, correcta (base cero), explicación, criterio observable.
const definitions = [
  ['inventarios','Fundamentos de inventarios','Calcular la demanda que debe cubrirse durante la entrega.',
   'Una bodega demanda 12 unidades al día y recibe un pedido después de 4 días. Sin protección adicional, ¿cuántas unidades debe cubrir?',
   ['16 unidades','48 unidades','36 unidades'],1,'12 × 4 = 48 unidades.',
   'Identificar demanda diaria y plazo, multiplicarlos y expresar el resultado en unidades.'],
  ['recepcion','Control de mercancías','Identificar diferencias entre documentos y recepción física.',
   'El documento indica 80 unidades y el conteo físico confirma 77. ¿Qué corresponde registrar y gestionar?',
   ['80 unidades para cerrar el pedido','77 recibidas y una diferencia de 3 por documentar y comunicar','77 unidades sin informar la diferencia'],1,
   'El registro refleja las 77 recibidas; la diferencia de 3 requiere trazabilidad.',
   'Reconocer la cantidad recibida, calcular la diferencia y seleccionar su documentación.'],
  ['almacenamiento','Almacenamiento','Aplicar FEFO sin confundirlo con el orden de recepción.',
   'El lote A llegó antes y vence en septiembre; el lote B llegó después y vence en agosto del mismo año. Bajo FEFO, ¿cuál sale primero?',
   ['A, porque llegó primero','Cualquiera, si tienen la misma cantidad','B, porque vence antes'],2,
   'FEFO prioriza el vencimiento: agosto precede a septiembre.',
   'Elegir el lote por fecha de vencimiento, independientemente de la llegada.'],
  ['abastecimiento','Gestión de abastecimiento','Distinguir el punto de pedido del tamaño del pedido.',
   'La demanda es de 18 unidades/día, el plazo de 3 días y la protección de 12 unidades. ¿Cuál es el punto de pedido sencillo?',
   ['66 unidades','54 unidades','30 unidades'],0,'18 × 3 + 12 = 66. Este umbral no es automáticamente la cantidad a comprar.',
   'Sumar demanda durante el plazo y protección; explicar que el resultado indica cuándo reponer.'],
  ['proteccion','Stock de protección','Separar consumo esperado y reserva adicional.',
   'Se esperan 45 unidades de consumo durante la entrega y se fijan 9 de protección. ¿Cuál es el umbral sencillo de reposición?',
   ['45 unidades','54 unidades','9 unidades'],1,'45 + 9 = 54; solo 9 corresponden a la reserva adicional.',
   'Distinguir la reserva de 9 unidades del umbral total de 54.'],
  ['costos','Costos de inventario','Calcular almacenamiento y reconocer su efecto en el costo total.',
   'Se mantienen exactamente 30 unidades durante 2 días a $20 por unidad y día. ¿Cuál es su costo de almacenamiento?',
   ['$600','$60','$1.200'],2,'30 × 2 × 20 = 1.200. El costo de adquisición es un componente adicional.',
   'Multiplicar unidades, días y tarifa, manteniendo las unidades de medida.'],
  ['entregas','Tiempos de entrega','Ubicar la recepción en el día correcto del simulador.',
   'Se realiza un pedido el día 2 con plazo de 3 días. Según las reglas de Stock-Quest, ¿cuándo se recibe?',
   ['Al inicio del día 5','Al inicio del día 3','Al final del día 2'],0,'2 + 3 = 5. Se recibe al inicio de ese día, antes de atender su demanda.',
   'Identificar el día 5 y reconocer que el pedido no corrige faltantes de días anteriores.'],
  ['logistica','Fundamentos de logística','Calcular servicio por unidades y contrastarlo con costos.',
   'Se atienden 144 de 180 unidades demandadas. ¿Cuál es el nivel de servicio por unidades?',
   ['90 %','80 %','75 %'],1,'144 / 180 × 100 = 80 %. Este porcentaje no describe por sí solo los costos.',
   'Calcular 80 % y reconocer que un indicador aislado no resume toda la operación.'],
  ['seguridad','Seguridad y buenas prácticas','Priorizar la gestión de una condición insegura en un caso ficticio.',
   'En un caso simulado, una carga obstruye una salida. ¿Qué decisión sigue la microlección?',
   ['Continuar hasta terminar el turno','Moverla con cualquier equipo aunque no exista capacitación','Reportar y gestionar el despeje seguro según el procedimiento'],2,
   'La microlección prioriza comunicar y gestionar la condición de forma segura.',
   'Elegir la gestión del riesgo sin proponer maniobras improvisadas.']
];
assert.equal(source.lessons.length, definitions.length);
const profiles = ['Apto','Bloqueo_Cognitivo','Exceso_Confianza'];
const lessons = definitions.map(([key,title,objective,question,options,correct,explanation,criterion]) => {
  const index = source.lessons.findIndex(l => l.title === title);
  assert(index >= 0, `No existe ${title}`);
  const original = source.lessons[index];
  return {
    id: `refuerzo-${key}`, type: 'microleccion', title: original.lesson, topic: title,
    availability: 'contenido_en_repositorio_no_verificado_en_base',
    source: {file:'content/stockquest.json', pointer:`/lessons/${index}`, moduleTitle:title, lessonTitle:original.lesson},
    selection: ['recepcion','almacenamiento','seguridad'].includes(key) ? 'solo_evidencia_temática_explicita_o_seleccion_manual' : 'reglas_o_plantilla',
    objective, profiles, difficulty: 'introductoria',
    estimatedMinutes: {reading:5, guidedPractice:4, reassessment:3, total:12, basis:'estimacion_didactica_no_observacion'},
    prerequisites: {policy:'respetar_desbloqueo_secuencial_existente', previousLessonRefs:definitions.slice(0,index).map(d=>`refuerzo-${d[0]}`),
      onUnavailable:'marcar_PENDIENTE_PRERREQUISITOS_y_listar_faltantes_sin_omitir_bloqueo'},
    practice: {availability:'actividad_nueva_definida_en_catalogo_no_integrada_en_UI',
      instructions:['Leer la microlección y resolver su pregunta original.', 'Explicar los datos y el procedimiento; consultar la explicación tras responder.', 'Resolver la variante de reevaluación sin mostrar antes la respuesta.'],
      originalQuestionRef:`/lessons/${index}/question`, originalAnswerRef:`/lessons/${index}/correct`},
    reassessment: {id:`reevaluacion-${key}-v1`, synthetic:true, question,options,correctIndex:correct,explanation,
      grading:'seleccion_unica', passRule:{correctAnswersRequired:1,questions:1}, observationCriterion:criterion,
      interpretation:'Comprueba este ejercicio; no acredita dominio, cambio de perfil ni eficacia del refuerzo.',
      afterFailure:'mostrar_explicacion_y_programar_otro_intento_identificado_como_repeticion'},
    evidenceToRecord:['activityId','catalogVersion','synthetic','answerIndex','correct','attemptNumber','completedAt'],
    explanationAssessment:'El criterio explicativo es orientativo; no se califica automáticamente texto libre en esta versión.'
  };
});
const catalogue = {
  schemaVersion:1, id:'stockquest-refuerzo-sintetico-v1', version:'1.0.1', date:'2026-12-01', language:'es',
  purpose:'Ejercicio pedagógico de dos agentes con aprendices, indicadores, informes y resultados sintéticos.',
  syntheticOnly:true, implementationStatus:'catalogo_integrado_en_planificador_sintetico',
  source:{file:'content/stockquest.json',version:source.version,sha256:crypto.createHash('sha256').update(sourceBytes).digest('hex')},
  inputContract:{reportStatus:'CLASIFICADO',profileField:'profile',indicatorField:'indicators',profiles,
    incompleteReportAction:'PENDIENTE_INFORMACION_sin_plan_correctivo',
    syntheticProvenance:'El informe v1 no incluye bandera synthetic. El futuro planificador debe exigir procedencia de fixtures o un sobre synthetic=true verificado; no inferirla del nombre del modelo.',
    neverInfer:['No atribuir una dificultad temática únicamente al perfil.','No interpretar puntuaciones Weka como certeza calibrada.','No convertir resultados de los escenarios de 7/10 días a indicadores de entrenamiento de 14 días sin un adaptador explícito.']},
  lessons,
  scenarios:source.scenarios.map((s,i)=>({id:`practica-${i+1}`,type:'simulacion',title:s.title,
    source:{file:'content/stockquest.json',pointer:`/scenarios/${i}`,catalogueScenarioId:s.id},
    availability:'escenario_en_repositorio_no_verificado_en_base',difficulty:i===0?'inicial':'ampliacion',days:s.demand.length,leadTimeDays:s.leadTime,
    objective:i===0?'Practicar cobertura de demanda y reposición en un caso corto.':'Comparar decisiones ante mayor demanda y plazo de entrega.',
    estimatedMinutes:i===0?15:20,
    prerequisites:{lessonRefs:i===0?['refuerzo-inventarios','refuerzo-abastecimiento','refuerzo-entregas']:['refuerzo-abastecimiento','refuerzo-proteccion','refuerzo-costos','refuerzo-entregas'],previousScenarioRef:i===0?null:'practica-1'},
    completion:{rule:'finalizar_todos_los_dias_y_registrar_resultado',successThreshold:null,
      comparison:'Comparar servicio, costos y días con faltantes solo en el mismo escenario y condiciones. Completar no demuestra mejora.'},
    telemetry:{serviceRate:'unidades_atendidas/unidades_demandadas',stockoutDays:'numero_de_dias_con_timeline.lost_mayor_que_cero',
      profit:'resultado.profit',note:'No equiparar unidades perdidas a días con quiebres ni beneficio a costo operativo.'},
    automaticReclassification:false})),
  selectionPolicy:{kind:'heuristica_pedagogica_sintetica_no_aprendida',
    order:['validar_procedencia_sintetica_y_estado','evaluar_reglas_en_prioridad_descendente','deduplicar_actividades','completar_con_plantilla_del_perfil_hasta_el_limite','comprobar_prerrequisitos','aplicar_metodo_del_perfil'],
    maxMicroLessons:3, maxScenarios:1, tieBreak:'orden_del_catalogo',
    prerequisiteBudget:'Los prerrequisitos faltantes se listan por separado; no se declaran satisfechos ni se ejecutan saltos de la ruta.',
    missingIndicatorPolicy:'No evaluar la regla si falta su indicador; no sustituirlo por cero.',
    overlappingRules:'Se permite más de una regla. Se agregan sus referencias por prioridad y se corta al límite; las restantes quedan como recomendaciones diferidas.'},
  selectionRules:[
    {id:'conceptos',priority:30,profiles,when:{field:'tasa_acierto_conceptual',operator:'lt',value:0.6},lessonRefs:['refuerzo-inventarios'],
      rationale:'Repaso general ante acierto bajo en el fixture.',thresholdBasis:'0.6 es una convención para la demostración, no un umbral validado.'},
    {id:'faltantes',priority:20,profiles,when:{field:'quiebres_stock_generados',operator:'gt',value:0},lessonRefs:['refuerzo-entregas','refuerzo-abastecimiento'],
      rationale:'Practicar anticipación y punto de pedido cuando hubo días con demanda no atendida.',thresholdBasis:'Cualquier quiebre activa práctica; no prueba una causa ni redefine la clase.'},
    {id:'almacenamiento-costoso',priority:10,profiles,when:{field:'sobrecosto_almacenamiento',operator:'gt',value:0},lessonRefs:['refuerzo-costos','refuerzo-proteccion'],
      rationale:'Revisar el componente de almacenamiento sin afirmar que todo costo positivo es un error.',thresholdBasis:'Regla exploratoria para fixtures; no comparar costos absolutos entre escenarios.'}
  ],
  profileTemplates:[
    {profile:'Bloqueo_Cognitivo',goal:'Practicar el razonamiento paso a paso antes de repetir una decisión.',
      defaultLessonRefs:['refuerzo-inventarios','refuerzo-entregas','refuerzo-abastecimiento'],scenarioRef:'practica-1',
      method:['Descomponer datos y pregunta.','Resolver el ejemplo con ayuda explícita.','Resolver la variante sin ayuda.','Realizar una práctica y registrar resultados sin exigir responder más rápido.'],
      planStatus:'PROPUESTA_PEDAGOGICA_SINTETICA'},
    {profile:'Exceso_Confianza',goal:'Comprobar supuestos y anticipar consecuencias antes de confirmar.',
      defaultLessonRefs:['refuerzo-abastecimiento','refuerzo-costos','refuerzo-proteccion'],scenarioRef:'practica-1',
      method:['Registrar una predicción del resultado.','Comprobar demanda, plazo, pedidos pendientes y costos.','Justificar la decisión antes de ejecutarla.','Contrastar predicción y resultado sin inventar una mejora.'],
      planStatus:'PROPUESTA_PEDAGOGICA_SINTETICA'},
    {profile:'Apto',goal:'Consolidar conceptos y explorar un escenario de mayor dificultad.',
      defaultLessonRefs:['refuerzo-logistica'],scenarioRef:'practica-2',
      method:['Resolver una variante de consolidación.','Comprobar los prerrequisitos del escenario.','Comparar decisiones y resultados en el mismo escenario.'],
      planStatus:'PROPUESTA_PEDAGOGICA_SINTETICA'}
  ],
  outcomePolicy:{synthetic:true,recordBaselineAndFollowupSeparately:true,automaticProfileChange:false,
    prohibit:'No generar una mejora predeterminada ni presentarla como eficacia observada. Un resultado de seguimiento simulado debe conservar su procedencia y parámetros.',
    review:'La revisión docente puede representarse con un rol simulado. No declarar aprobación real ni modificar el requiresTeacherReview del informe original.'},
  integration:{ids:'Los IDs refuerzo-* y practica-* son propios de este catálogo, no IDs JDBC.',
    resolveLessons:'Resolver por enlace explícito a módulo/lección; la carga actual crea IDs en la base. Ante ausencia o coincidencia ambigua, bloquear la actividad.',
    resolveScenarios:'El script de carga no conserva el ID del JSON: resolver mediante un mapeo explícito y comprobar parámetros, no asumir equivalencia de IDs.',
    answerVisibility:'correctIndex y explanation son material interno de evaluación. No incluirlos en el DTO del aprendiz antes de responder.',
    pending:['Mapeo a IDs operativos para una futura interfaz; el plan actual usa referencias al catálogo sintético','Interfaz de ejecución de actividades','Registro sintético de respuestas y seguimiento']}
};
// Verificación referencial del artefacto generado, sin ejecutar el futuro planificador.
const ids = new Set([...lessons,...catalogue.scenarios].map(a=>a.id));
assert.equal(ids.size,11);
for(const lesson of lessons){
  assert(lesson.reassessment.correctIndex>=0&&lesson.reassessment.correctIndex<lesson.reassessment.options.length);
  assert.notEqual(lesson.reassessment.question,source.lessons[Number(lesson.source.pointer.split('/').pop())].question);
  for(const ref of lesson.prerequisites.previousLessonRefs)assert(ids.has(ref));
}
for(const rule of catalogue.selectionRules)for(const ref of rule.lessonRefs)assert(ids.has(ref));
for(const template of catalogue.profileTemplates){for(const ref of template.defaultLessonRefs)assert(ids.has(ref));assert(ids.has(template.scenarioRef));}
for(const scenario of catalogue.scenarios){for(const ref of scenario.prerequisites.lessonRefs)assert(ids.has(ref));if(scenario.prerequisites.previousScenarioRef)assert(ids.has(scenario.prerequisites.previousScenarioRef));}
const output=path.join(root,'content/catalogo-refuerzo-sintetico.v1.json');
fs.writeFileSync(output,JSON.stringify(catalogue,null,2)+'\n');
console.log(JSON.stringify({file:output,microlecciones:lessons.length,reevaluaciones:lessons.length,escenarios:catalogue.scenarios.length,plantillas:catalogue.profileTemplates.length,referencias:'OK',syntheticOnly:true},null,2));
