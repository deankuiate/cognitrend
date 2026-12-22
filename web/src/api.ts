export type Session = {
  id: string; gameType: string; reactionMs: number; accuracy: number;
  completionSec: number; rtStd: number; playedAt: string;
};
export type Trend = {
  status: "STABLE" | "TREND_SHIFT" | "INSUFFICIENT_DATA";
  trendScore: number | null; sessionsUsed: number; modelVersion: string | null; message: string;
};
export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message); }
}

async function call<T>(path: string, token: string | null, body?: unknown): Promise<T> {
  const res = await fetch(path, {
    method: body === undefined ? "GET" : "POST",
    headers: { "Content-Type": "application/json", ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  if (!res.ok) {
    let detail = res.statusText;
    try { detail = (await res.json()).detail ?? detail; } catch { /* non-JSON error body */ }
    throw new ApiError(res.status, detail || `Request failed (${res.status})`);
  }
  return res.json() as Promise<T>;
}

export const auth = (mode: "login" | "register", username: string, password: string) =>
  call<{ token: string }>(`/api/auth/${mode}`, null, { username, password });
export const getSessions = (t: string) => call<Session[]>("/api/sessions?limit=50", t);
export const getTrend = (t: string) => call<Trend>("/api/trend", t);
export const addSession = (t: string, s: Omit<Session, "id" | "playedAt">) => call<Session>("/api/sessions", t, s);

/** Fake player for demos: 'declining' drifts slower/less accurate each session. Mirrors scripts/seed_demo.py. */
export function demoSession(i: number, profile: "stable" | "declining") {
  const d = profile === "declining" ? 0.01 * i : 0;
  const noise = (s: number) => Math.exp((Math.random() * 2 - 1) * s);
  return {
    gameType: "memory",
    reactionMs: 900 * (1 + d) * noise(0.05),
    accuracy: Math.min(1, Math.max(0, 0.88 - 0.5 * d + (Math.random() - 0.5) * 0.06)),
    completionSec: 85 * (1 + 0.8 * d) * noise(0.05),
    rtStd: 180 * (1 + 1.5 * d) * noise(0.08),
  };
}
