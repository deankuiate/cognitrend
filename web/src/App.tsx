import { useCallback, useEffect, useRef, useState } from "react";
import { ApiError, Session, Trend, addSession, auth, demoSession, getSessions, getTrend } from "./api";
import LineChart from "./LineChart";

const LABEL: Record<Trend["status"], string> = {
  STABLE: "Stable", TREND_SHIFT: "Trend shift detected", INSUFFICIENT_DATA: "Not enough data yet",
};

function randomHex(bytes: number): string {
  const a = new Uint8Array(bytes);
  crypto.getRandomValues(a);
  return Array.from(a, (b) => b.toString(16).padStart(2, "0")).join("");
}

/** Creates a throwaway account with random credentials. Nothing is typed, and the password is never stored. */
async function createAnonymousToken(): Promise<string> {
  return (await auth("register", `anon_${randomHex(8)}`, randomHex(16))).token;
}

function TrendCard({ trend }: { trend: Trend | null }) {
  if (!trend) return <section className="card"><h2>Trend</h2><p className="muted">Loading…</p></section>;
  const score = trend.trendScore;
  return (
    <section className="card">
      <h2>Trend</h2>
      <span className={`badge ${trend.status}`}>{LABEL[trend.status]}</span>
      {score !== null && (
        <>
          <div className="meter" aria-label={`Model score ${(score * 100).toFixed(0)} percent`}>
            <div className={`fill ${trend.status}`} style={{ width: `${score * 100}%` }} />
          </div>
          <p className="muted">Model score {(score * 100).toFixed(0)}% · last {trend.sessionsUsed} sessions · {trend.modelVersion}</p>
        </>
      )}
      <p className="note">{trend.message}</p>
    </section>
  );
}

export default function App() {
  const [token, setToken] = useState<string | null>(() => sessionStorage.getItem("token"));
  const [sessions, setSessions] = useState<Session[]>([]);
  const [trend, setTrend] = useState<Trend | null>(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  const [setupError, setSetupError] = useState("");
  const starting = useRef(false);

  const startProfile = useCallback(async () => {
    if (starting.current) return;
    starting.current = true;
    setSetupError("");
    try {
      const t = await createAnonymousToken();
      sessionStorage.setItem("token", t);
      setToken(t);
    } catch (err) {
      setSetupError(err instanceof Error ? err.message : "Could not create an anonymous profile");
    } finally {
      starting.current = false;
    }
  }, []);

  // Drops the current anonymous profile; the effect below then creates a fresh one.
  const resetProfile = useCallback(() => {
    sessionStorage.removeItem("token");
    setToken(null); setSessions([]); setTrend(null);
  }, []);

  useEffect(() => { if (!token) void startProfile(); }, [token, startProfile]);

  const refresh = useCallback(async () => {
    if (!token) return;
    setError("");
    try {
      setSessions(await getSessions(token));
      setTrend(await getTrend(token));
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) return resetProfile();
      setError(err instanceof Error ? err.message : "Could not load data");
    }
  }, [token, resetProfile]);

  useEffect(() => { void refresh(); }, [refresh]);

  async function simulate(profile: "stable" | "declining") {
    if (!token) return;
    setBusy(true); setError("");
    try {
      for (let i = 0; i < 25; i++) await addSession(token, demoSession(i, profile));
    } catch (err) { setError(err instanceof Error ? err.message : "Could not add sessions"); }
    await refresh();
    setBusy(false);
  }

  if (!token) {
    return (
      <main>
        <section className="card login">
          <h1>CogniTrend</h1>
          {setupError ? (
            <>
              <p className="error" role="alert">{setupError}</p>
              <button onClick={() => void startProfile()}>Try again</button>
            </>
          ) : (
            <p className="muted">Setting up your anonymous profile…</p>
          )}
        </section>
      </main>
    );
  }

  const chrono = [...sessions].reverse(); // API returns newest first
  return (
    <main>
      <header>
        <h1>CogniTrend</h1>
        <button className="link" onClick={resetProfile}>Start fresh</button>
      </header>
      <p className="muted">No sign-up needed. You're using a random anonymous profile; "Start fresh" discards it.</p>
      {error && <p className="error" role="alert">{error}</p>}
      <TrendCard trend={trend} />
      <section className="card">
        <h2>Performance over time</h2>
        <div className="charts">
          <LineChart title="Reaction time" unit=" ms" color="#d9822b" values={chrono.map((s) => s.reactionMs)} />
          <LineChart title="Accuracy" unit="%" color="#2b7de9" values={chrono.map((s) => s.accuracy * 100)} />
        </div>
      </section>
      <section className="card">
        <h2>Try it with a simulated player</h2>
        <p className="muted">Adds 25 synthetic sessions to your account, then re-scores the trend.</p>
        <div className="row">
          <button disabled={busy} onClick={() => simulate("stable")}>Add stable player</button>
          <button disabled={busy} onClick={() => simulate("declining")}>Add declining player</button>
        </div>
      </section>
      <section className="card">
        <h2>Recent sessions <span className="muted">({sessions.length})</span></h2>
        <div className="table-wrap">
          <table>
            <thead><tr><th>When</th><th>Game</th><th>Reaction</th><th>Accuracy</th><th>Time</th></tr></thead>
            <tbody>
              {sessions.slice(0, 10).map((s) => (
                <tr key={s.id}>
                  <td>{new Date(s.playedAt).toLocaleString()}</td><td>{s.gameType}</td>
                  <td>{s.reactionMs.toFixed(0)} ms</td><td>{(s.accuracy * 100).toFixed(0)}%</td><td>{s.completionSec.toFixed(0)} s</td>
                </tr>
              ))}
              {sessions.length === 0 && <tr><td colSpan={5} className="muted">No sessions yet. Try the simulated player above.</td></tr>}
            </tbody>
          </table>
        </div>
      </section>
      <p className="muted foot">Trend indicator only. Not a diagnosis. Models are trained on synthetic data.</p>
    </main>
  );
}