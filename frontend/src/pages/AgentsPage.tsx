import { useEffect, useRef, useState } from "react";
import { request } from "../services/http";
import "./agents.css";

type Session = {
  id: string;
  seed: string;
  createdAt: string;
  parentId: string | null;
  indicators: Record<string, string | number>;
};
type Report = {
  profile: string;
  status: string;
  explanation: string;
  scores: Record<string, number>;
  modelVersion: string;
};
type Scenario = {
  rules?: {
    leadTime: number;
    unitCost: number;
    salePrice: number;
    holdingCost: number;
    shortageCost: number;
    orderCost: number;
  };
  orders: number[];
  stock: number;
  profit: number;
  serviceRate: number;
  totalDays: number;
  maxOrder: number;
  timeline: {
    day: number;
    demand: number;
    received: number;
    ordered: number;
    lost: number;
    stock: number;
  }[];
};
type Action = {
  requestId: string;
  activityId: string;
  planId: string;
  createdAt: string;
  input?: { answer?: number; day?: number; quantity?: number };
  result: { completed: boolean; correct: boolean | null; feedback: string };
};
type Activity = {
  id: string;
  type: string;
  title: string;
  objective: string;
  estimatedMinutes: number;
  reassessment: { question: string; options: string[] } | null;
};
type View = {
  session: Session;
  report: Report;
  previousReport: Report | null;
  plan: {
    id: string;
    goal: string;
    status: string;
    method: string[];
    activities: Activity[];
    reassessmentPolicy: string;
  };
  lessons: { activityId: string; body: string }[];
  scenarios: Record<string, Scenario>;
  history: Action[];
};
type Summary = {
  session: Session;
  profile: string;
  answeredActivities: number;
  totalActivities: number;
};
const base = "/admin/agents/sessions";
const date = (value: string) => new Date(value).toLocaleString("es-CO");
export default function AgentsPage() {
  const [sessions, setSessions] = useState<Summary[]>([]),
    [view, setView] = useState<View | null>(null);
  const [seed, setSeed] = useState("Apto"),
    [tab, setTab] = useState("Informe"),
    [busy, setBusy] = useState(false),
    [error, setError] = useState("");
  const [activityId, setActivityId] = useState(""),
    [answer, setAnswer] = useState<number | null>(null),
    [quantity, setQuantity] = useState(0);
  const [indicators, setIndicators] = useState<Record<string, string | number>>(
    {},
  );
  const pending = useRef(new Map<string, string>());
  function select(v: View) {
    setView(v);
    setIndicators({ ...v.session.indicators });
    setActivityId(v.plan.activities[0]?.id ?? "");
    setAnswer(null);
    setQuantity(0);
  }
  async function refresh() {
    setSessions(await request<Summary[]>(base));
  }
  async function reloadSelected() {
    await refresh();
    if (view) setView(await request<View>(`${base}/${view.session.id}`));
  }
  async function run(work: () => Promise<void>) {
    setBusy(true);
    setError("");
    try {
      await work();
    } catch (e) {
      setError(e instanceof Error ? e.message : "No se pudo completar.");
    } finally {
      setBusy(false);
    }
  }
  useEffect(() => {
    void run(async () => {
      await refresh();
      const id = new URLSearchParams(location.search).get("sesion");
      if (id) select(await request<View>(`${base}/${encodeURIComponent(id)}`));
    });
  }, []);
  async function mutate(
    path: string,
    body: Record<string, unknown>,
    isView = false,
  ) {
    await run(async () => {
      const key = JSON.stringify([path, body]);
      const requestId = pending.current.get(key) ?? crypto.randomUUID();
      pending.current.set(key, requestId);
      const result = await request<View>(path, "POST", { ...body, requestId });
      pending.current.delete(key);
      if (isView) select(result);
      else if (view) {
        const updated = await request<View>(`${base}/${view.session.id}`);
        setView(updated);
        setAnswer(null);
      }
      await refresh();
    });
  }
  const activity = view?.plan.activities.find((a) => a.id === activityId);
  const history = view?.history.filter((a) => a.planId === view.plan.id) ?? [];
  const completed = new Set(
    history.filter((a) => a.result.completed).map((a) => a.activityId),
  );
  const last = history.filter((a) => a.activityId === activityId).at(-1);
  const scenario = view?.scenarios[activityId];
  return (
    <div className="agents-page" aria-busy={busy}>
      <header className="agents-heading">
        <div>
          <span className="agents-eyebrow">SIMULACIÓN PEDAGÓGICA</span>
          <h1>Laboratorio de agentes</h1>
          <p>Del informe al plan. De la práctica a una nueva evaluación.</p>
        </div>
        <span className="agents-badge">100 % datos sintéticos</span>
      </header>
      {error && (
        <div className="agents-error" role="alert">
          {error}
        </div>
      )}
      <div className="agents-grid">
        <aside className="agents-panel">
          <h2>Sesiones de prueba</h2>
          <label>
            Perfil inicial
            <select
              disabled={busy}
              value={seed}
              onChange={(e) => setSeed(e.target.value)}
            >
              {["Apto", "Bloqueo_Cognitivo", "Exceso_Confianza"].map((p) => (
                <option key={p}>{p}</option>
              ))}
            </select>
          </label>
          <button
            className="agents-primary"
            disabled={busy}
            onClick={() => void mutate(base, { seed }, true)}
          >
            Crear sesión sintética
          </button>
          <button disabled={busy} onClick={() => void run(reloadSelected)}>
            Actualizar lista
          </button>
          <p className="agents-muted">
            Tus últimas 100 sesiones. Las clasifica el modelo Weka.
          </p>
          <div className="agents-session-list">
            {sessions.map((s) => (
              <button
                key={s.session.id}
                disabled={busy}
                aria-pressed={view?.session.id === s.session.id}
                onClick={() =>
                  void run(async () =>
                    select(await request<View>(`${base}/${s.session.id}`)),
                  )
                }
              >
                <strong>{s.profile}</strong>
                <small>{date(s.session.createdAt)}</small>
                <span>
                  {s.answeredActivities}/{s.totalActivities} actividades{" "}
                  {s.session.parentId ? "· Reevaluación" : ""}
                </span>
              </button>
            ))}
          </div>
          {!sessions.length && <p>No hay sesiones todavía.</p>}
        </aside>
        <section className="agents-panel agents-workspace">
          {!view ? (
            <div className="agents-empty">
              <span className="agents-eyebrow">
                TU ESPACIO DE EXPERIMENTACIÓN
              </span>
              <h2>Prueba el ciclo completo</h2>
              <p>
                Crea una sesión para consultar la clasificación, realizar el
                plan y comparar una reevaluación.
              </p>
            </div>
          ) : (
            <>
              <div className="agents-workspace-heading">
                <div>
                  <span className="agents-eyebrow">INFORME DISPONIBLE</span>
                  <h2>{view.report.profile}</h2>
                  <p>{date(view.session.createdAt)}</p>
                </div>
                <strong>
                  {completed.size}/{view.plan.activities.length} actividades
                </strong>
              </div>
              <nav className="agents-tabs" aria-label="Vistas de la sesión">
                {["Informe", "Plan y actividades", "Seguimiento"].map((t) => (
                  <button
                    key={t}
                    aria-pressed={tab === t}
                    onClick={() => setTab(t)}
                  >
                    {t}
                  </button>
                ))}
              </nav>
              {tab === "Informe" && (
                <>
                  <h3>Agente 1 · Análisis del aprendizaje</h3>
                  <p>{view.report.explanation}</p>
                  <div className="agents-scores">
                    {Object.entries(view.report.scores).map(([p, score]) => (
                      <label key={p}>
                        {p}
                        <strong>{(score * 100).toFixed(1)} %</strong>
                        <progress max={1} value={score} />
                      </label>
                    ))}
                  </div>
                  <p className="agents-muted">
                    Puntuaciones del modelo {view.report.modelVersion}. Perfil
                    pedagógico sintético, no diagnóstico psicológico.
                  </p>
                  <details>
                    <summary>Ver los 15 indicadores de entrada</summary>
                    <dl>
                      {Object.entries(view.session.indicators).map(([k, v]) => (
                        <div key={k}>
                          <dt>{k.replaceAll("_", " ")}</dt>
                          <dd>{v}</dd>
                        </div>
                      ))}
                    </dl>
                  </details>
                </>
              )}
              {tab === "Plan y actividades" && (
                <>
                  <h3>Agente 2 · Plan de refuerzo</h3>
                  <p>{view.plan.goal}</p>
                  <ul>
                    {view.plan.method.map((m) => (
                      <li key={m}>{m}</li>
                    ))}
                  </ul>
                  <p className="agents-muted">
                    Prerrequisitos preparados para la demostración sintética. No
                    representan respuestas realizadas.
                  </p>
                  <label>
                    Actividad
                    <select
                      disabled={busy}
                      value={activityId}
                      onChange={(e) => {
                        setActivityId(e.target.value);
                        setAnswer(null);
                        setQuantity(0);
                      }}
                    >
                      {view.plan.activities.map((a) => (
                        <option key={a.id} value={a.id}>
                          {completed.has(a.id) ? "✓ " : ""}
                          {a.title}
                        </option>
                      ))}
                    </select>
                  </label>
                  {activity && (
                    <article className="agents-activity">
                      <span className="agents-eyebrow">
                        {activity.estimatedMinutes} MIN · {activity.type}
                      </span>
                      <h3>{activity.title}</h3>
                      <p>{activity.objective}</p>
                      <div className="agents-lesson">
                        {
                          view.lessons.find((l) => l.activityId === activityId)
                            ?.body
                        }
                      </div>
                      {activity.reassessment && (
                        <fieldset disabled={busy || completed.has(activityId)}>
                          <legend>{activity.reassessment.question}</legend>
                          {activity.reassessment.options.map((option, i) => (
                            <label className="agents-option" key={option}>
                              <input
                                type="radio"
                                name={activityId}
                                checked={answer === i}
                                onChange={() => setAnswer(i)}
                              />
                              {option}
                            </label>
                          ))}
                          <button
                            className="agents-primary"
                            disabled={answer === null}
                            onClick={() =>
                              void mutate(
                                `${base}/${view.session.id}/answers`,
                                { planId: view.plan.id, activityId, answer },
                              )
                            }
                          >
                            Registrar respuesta sintética
                          </button>
                        </fieldset>
                      )}
                      {scenario && (
                        <>
                          {scenario.rules && (
                            <p className="agents-muted">
                              Entrega: {scenario.rules.leadTime} días · Compra:{" "}
                              {scenario.rules.unitCost}/unidad · Venta:{" "}
                              {scenario.rules.salePrice}/unidad ·
                              Almacenamiento: {scenario.rules.holdingCost}
                              /unidad/día · Faltante:{" "}
                              {scenario.rules.shortageCost}/unidad · Pedido:{" "}
                              {scenario.rules.orderCost}. El resultado incluye
                              el costo del inventario inicial. Valores en
                              unidades monetarias sintéticas.
                            </p>
                          )}
                          <div className="agents-metrics">
                            <span>
                              Stock <strong>{scenario.stock}</strong>
                            </span>
                            <span>
                              Resultado{" "}
                              <strong>{scenario.profit.toFixed(2)}</strong>
                            </span>
                            <span>
                              Servicio{" "}
                              <strong>
                                {(scenario.serviceRate * 100).toFixed(1)} %
                              </strong>
                            </span>
                          </div>
                          <label>
                            Pedido del día{" "}
                            {Math.min(
                              scenario.orders.length + 1,
                              scenario.totalDays,
                            )}{" "}
                            de {scenario.totalDays}
                            <input
                              type="number"
                              min={0}
                              max={scenario.maxOrder}
                              step={1}
                              value={quantity}
                              disabled={busy || completed.has(activityId)}
                              onChange={(e) =>
                                setQuantity(Number(e.target.value))
                              }
                            />
                          </label>
                          <button
                            disabled={
                              busy ||
                              completed.has(activityId) ||
                              !Number.isInteger(quantity) ||
                              quantity < 0 ||
                              quantity > scenario.maxOrder
                            }
                            onClick={() =>
                              void mutate(
                                `${base}/${view.session.id}/decisions`,
                                {
                                  planId: view.plan.id,
                                  activityId,
                                  day: scenario.orders.length,
                                  quantity,
                                },
                              )
                            }
                          >
                            Ejecutar día
                          </button>
                          <div className="agents-table">
                            <table>
                              <thead>
                                <tr>
                                  {[
                                    "Día",
                                    "Demanda",
                                    "Recibido",
                                    "Pedido",
                                    "Faltantes",
                                    "Stock",
                                  ].map((c) => (
                                    <th key={c}>{c}</th>
                                  ))}
                                </tr>
                              </thead>
                              <tbody>
                                {scenario.timeline.map((d) => (
                                  <tr key={d.day}>
                                    {[
                                      d.day,
                                      d.demand,
                                      d.received,
                                      d.ordered,
                                      d.lost,
                                      d.stock,
                                    ].map((v, i) => (
                                      <td key={i}>{v}</td>
                                    ))}
                                  </tr>
                                ))}
                              </tbody>
                            </table>
                          </div>
                        </>
                      )}
                      {last && (
                        <p role="status" className="agents-feedback">
                          <strong>
                            {last.result.correct === true
                              ? "Respuesta correcta. "
                              : last.result.correct === false
                                ? "Respuesta incorrecta. Intenta nuevamente. "
                                : ""}
                          </strong>
                          {last.result.feedback}
                        </p>
                      )}
                    </article>
                  )}
                </>
              )}
              {tab === "Seguimiento" && (
                <>
                  <h3>Seguimiento y reevaluación</h3>
                  {view.previousReport && (
                    <p>
                      Perfil anterior:{" "}
                      <strong>{view.previousReport.profile}</strong> → actual:{" "}
                      <strong>{view.report.profile}</strong>.
                    </p>
                  )}
                  <p>{view.plan.reassessmentPolicy}</p>
                  <details>
                    <summary>
                      Historial de respuestas y decisiones ({history.length})
                    </summary>
                    <ol>
                      {history.map((a) => (
                        <li key={a.requestId}>
                          <strong>
                            {
                              view.plan.activities.find(
                                (x) => x.id === a.activityId,
                              )?.title
                            }
                          </strong>{" "}
                          · {date(a.createdAt)}
                          {a.input?.answer !== undefined && <p>Respuesta elegida: {view.plan.activities.find(x => x.id === a.activityId)?.reassessment?.options[a.input.answer]}</p>}
                          {a.input?.day !== undefined && <p>Día {a.input.day + 1} · Pedido: {a.input.quantity} unidades.</p>}
                          <p>{a.result.correct === true ? "Correcta. " : a.result.correct === false ? "Incorrecta. " : ""}{a.result.feedback}</p>
                        </li>
                      ))}
                    </ol>
                  </details>
                  <h3>Preparar nuevos indicadores sintéticos</h3>
                  <p>
                    Declara los 15 indicadores de otra ejecución ficticia. Las
                    respuestas no modifican automáticamente estos valores ni
                    garantizan una mejora.
                  </p>
                  <form
                    onSubmit={(e) => {
                      e.preventDefault();
                      void mutate(
                        `${base}/${view.session.id}/reevaluations`,
                        { indicators },
                        true,
                      );
                    }}
                  >
                    <fieldset
                      disabled={
                        busy ||
                        !view.plan.activities.length ||
                        completed.size !== view.plan.activities.length
                      }
                    >
                      <div className="agents-fields">
                        {Object.entries(indicators).map(([k, v]) => (
                          <label key={k}>
                            {k.replaceAll("_", " ")}
                            {typeof v === "number" ? (
                              <input
                                required
                                type="number"
                                step="any"
                                value={v}
                                onChange={(e) =>
                                  setIndicators({
                                    ...indicators,
                                    [k]: Number(e.target.value),
                                  })
                                }
                              />
                            ) : (
                              <input
                                required
                                value={v}
                                onChange={(e) =>
                                  setIndicators({
                                    ...indicators,
                                    [k]: e.target.value,
                                  })
                                }
                              />
                            )}
                          </label>
                        ))}
                      </div>
                      <button className="agents-primary" type="submit">
                        Generar nuevo informe y plan
                      </button>
                    </fieldset>
                  </form>
                  {completed.size !== view.plan.activities.length && (
                    <p className="agents-muted">
                      Completa todas las actividades para habilitar la
                      reevaluación.
                    </p>
                  )}
                </>
              )}
            </>
          )}
        </section>
      </div>
      <p className="agents-muted" role="status">
        {busy
          ? "Procesando…"
          : "Laboratorio privado del gestor · Los avisos de Telegram requieren configuración del servidor."}
      </p>
    </div>
  );
}
