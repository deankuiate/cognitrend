type Props = { title: string; values: number[]; unit: string; color: string; format?: (v: number) => string };

/** Dependency-free SVG line chart. Values are oldest -> newest. */
export default function LineChart({ title, values, unit, color, format = (v) => v.toFixed(0) }: Props) {
  const W = 360, H = 120, P = 8;
  if (values.length < 2) return <div className="chart"><h3>{title}</h3><p className="muted">Not enough sessions yet.</p></div>;
  const min = Math.min(...values), max = Math.max(...values), span = max - min || 1;
  const pts = values.map((v, i) => [P + (i / (values.length - 1)) * (W - 2 * P), H - P - ((v - min) / span) * (H - 2 * P)]);
  const line = pts.map(([x, y]) => `${x.toFixed(1)},${y.toFixed(1)}`).join(" ");
  const [lx, ly] = pts[pts.length - 1];
  return (
    <div className="chart">
      <h3>{title} <span className="muted">latest {format(values[values.length - 1])}{unit}</span></h3>
      <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label={`${title} over the last ${values.length} sessions`}>
        <polyline points={line} fill="none" stroke={color} strokeWidth="2.5" strokeLinejoin="round" strokeLinecap="round" />
        <circle cx={lx} cy={ly} r="4" fill={color} />
      </svg>
      <div className="range muted"><span>min {format(min)}{unit}</span><span>max {format(max)}{unit}</span></div>
    </div>
  );
}
