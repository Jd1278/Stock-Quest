import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import AgentsPage from "./AgentsPage";
import { request } from "../services/http";
jest.mock("../services/http", () => ({ request: jest.fn() }));
jest.mock("./agents.css", () => ({}));
const session = {
  id: "session",
  seed: "Apto",
  createdAt: "2026-12-01T00:00:00Z",
  parentId: null,
  indicators: { puntaje_evaluacion_teorica: 80 },
};
const activity = {
  id: "lesson",
  type: "microleccion",
  title: "Inventario",
  objective: "Calcular cobertura",
  estimatedMinutes: 5,
  reassessment: { question: "¿Cuántas unidades?", options: ["10", "20", "30"] },
};
const view = {
  session,
  report: {
    profile: "Apto",
    status: "CLASIFICADO",
    explanation: "Informe sintético",
    scores: { Apto: 1 },
    modelVersion: "fixture",
  },
  previousReport: null,
  plan: {
    id: "plan",
    goal: "Practicar",
    status: "PROPUESTA_PEDAGOGICA_SINTETICA",
    method: [],
    activities: [activity],
    reassessmentPolicy: "Sin mejora forzada",
  },
  lessons: [{ activityId: "lesson", body: "Texto de la lección" }],
  scenarios: {},
  history: [],
};
beforeEach(() => {
  jest.resetAllMocks();
  Object.defineProperty(crypto, "randomUUID", {
    configurable: true,
    value: jest.fn(() => "request-id"),
  });
});
test("un fallo de conexión conserva el identificador al reintentar la creación", async () => {
  let attempts = 0;
  (request as jest.Mock).mockImplementation(async (_path, method) => {
    if (method === "POST") {
      if (++attempts === 1) throw new Error("Conexión interrumpida");
      return view;
    }
    return [];
  });
  render(<AgentsPage />);
  const button = screen.getByRole("button", { name: "Crear sesión sintética" });
  await waitFor(() => expect(button).toBeEnabled());
  fireEvent.click(button);
  expect(await screen.findByRole("alert")).toHaveTextContent(
    "Conexión interrumpida",
  );
  fireEvent.click(button);
  await screen.findByText("Informe sintético");
  const calls = (request as jest.Mock).mock.calls.filter(
    (c) => c[1] === "POST",
  );
  expect(calls).toHaveLength(2);
  expect(calls[0][2].requestId).toBe(calls[1][2].requestId);
  fireEvent.click(screen.getByRole("button", { name: "Seguimiento" }));
  expect(
    screen.getByRole("button", { name: "Generar nuevo informe y plan" }),
  ).toBeDisabled();
});
test("registra una respuesta y muestra el resultado del servidor antes de permitir reevaluar", async () => {
  let answered = false;
  (request as jest.Mock).mockImplementation(async (path, method) => {
    if (path.endsWith("/answers")) {
      answered = true;
      return { completed: true };
    }
    if (method === "POST") return view;
    if (path.endsWith("/session"))
      return {
        ...view,
        history: answered
          ? [
              {
                requestId: "answer",
                activityId: "lesson",
                planId: "plan",
                createdAt: session.createdAt,
                result: {
                  completed: true,
                  correct: true,
                  feedback: "Correcto desde servidor",
                },
              },
            ]
          : [],
      };
    return [];
  });
  render(<AgentsPage />);
  await waitFor(() =>
    expect(
      screen.getByRole("button", { name: "Crear sesión sintética" }),
    ).toBeEnabled(),
  );
  fireEvent.click(
    screen.getByRole("button", { name: "Crear sesión sintética" }),
  );
  await screen.findByText("Informe sintético");
  fireEvent.click(screen.getByRole("button", { name: "Plan y actividades" }));
  expect(screen.queryByText("Correcto desde servidor")).not.toBeInTheDocument();
  fireEvent.click(screen.getByRole("radio", { name: "20" }));
  fireEvent.click(
    screen.getByRole("button", { name: "Registrar respuesta sintética" }),
  );
  await screen.findByText(/Correcto desde servidor/);
  expect(request).toHaveBeenCalledWith(
    expect.stringContaining("/answers"),
    "POST",
    expect.objectContaining({
      answer: 1,
      activityId: "lesson",
      planId: "plan",
    }),
  );
  fireEvent.click(screen.getByRole("button", { name: "Seguimiento" }));
  expect(
    screen.getByRole("button", { name: "Generar nuevo informe y plan" }),
  ).toBeEnabled();
});
