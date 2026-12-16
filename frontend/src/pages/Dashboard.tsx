import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { StatusText, formatDate } from '../components/Badges';
import Spinner from '../components/Spinner';
import type { Dashboard as DashboardData, Progress } from '../types';

function Bar({ p, cls }: { p: Progress; cls?: string }) {
  const pct = p.total ? (p.solved / p.total) * 100 : 0;
  return (
    <div className="bar-row">
      <div className="bar-label"><span>{p.name}</span><span className="muted">{p.solved}/{p.total}</span></div>
      <div className="bar"><div className={`bar-fill ${cls ?? ''}`} style={{ width: `${pct}%` }} /></div>
    </div>
  );
}

/** Last 26 weeks of activity as a GitHub-style grid. */
function Heatmap({ activity }: { activity: Record<string, number> }) {
  const weeks = useMemo(() => {
    const today = new Date();
    const start = new Date(Date.UTC(today.getUTCFullYear(), today.getUTCMonth(), today.getUTCDate() - 7 * 26 + 1));
    start.setUTCDate(start.getUTCDate() - start.getUTCDay());
    const cols: { date: string; count: number }[][] = [];
    for (let d = new Date(start); d <= today; d.setUTCDate(d.getUTCDate() + 1)) {
      if (d.getUTCDay() === 0) cols.push([]);
      const key = d.toISOString().slice(0, 10);
      cols[cols.length - 1].push({ date: key, count: activity[key] ?? 0 });
    }
    return cols;
  }, [activity]);
  const level = (n: number) => (n === 0 ? 0 : n < 3 ? 1 : n < 6 ? 2 : n < 10 ? 3 : 4);
  return (
    <div className="heatmap" role="img" aria-label="Submission activity for the last 26 weeks">
      {weeks.map((w, i) => (
        <div key={i} className="heat-col">
          {w.map((d) => <div key={d.date} className={`heat l${level(d.count)}`} title={`${d.date}: ${d.count} submissions`} />)}
        </div>
      ))}
    </div>
  );
}

export default function Dashboard() {
  const [d, setD] = useState<DashboardData | null>(null);
  const [error, setError] = useState('');
  useEffect(() => { api.dashboard().then(setD).catch((e) => setError(e.message)); }, []);

  if (error) return <main className="page"><p className="alert">{error}</p></main>;
  if (!d) return <Spinner />;
  return (
    <main className="page">
      <h1>Hi, {d.username}</h1>
      <div className="stats">
        <div className="card stat"><span className="stat-num">{d.solvedCount}<small>/{d.totalProblems}</small></span><span className="muted">Solved</span></div>
        <div className="card stat"><span className="stat-num">{d.acceptanceRate.toFixed(1)}%</span><span className="muted">Acceptance</span></div>
        <div className="card stat"><span className="stat-num">{d.totalSubmissions}</span><span className="muted">Submissions</span></div>
        <div className="card stat"><span className="stat-num">{d.currentStreak}🔥</span><span className="muted">Day streak (best {d.longestStreak})</span></div>
      </div>
      <div className="grid-2">
        <section className="card">
          <h3>By difficulty</h3>
          {d.byDifficulty.map((p) => (
            <Bar key={p.name} p={{ ...p, name: p.name.charAt(0) + p.name.slice(1).toLowerCase() }} cls={p.name.toLowerCase()} />
          ))}
        </section>
        <section className="card">
          <h3>By topic</h3>
          {d.byCategory.map((p) => <Bar key={p.name} p={p} />)}
        </section>
      </div>
      <section className="card">
        <h3>Activity</h3>
        <Heatmap activity={d.activity} />
      </section>
      <section className="card">
        <h3>Recent submissions</h3>
        {d.recentSubmissions.length === 0 ? <p className="muted">Nothing yet. <Link to="/">Solve your first problem</Link>.</p> : (
          <table className="table compact">
            <tbody>
              {d.recentSubmissions.map((s) => (
                <tr key={s.id}>
                  <td><Link to={`/problems/${s.problemSlug}`}>{s.problemTitle}</Link></td>
                  <td><Link to={`/submissions/${s.id}`}><StatusText status={s.status} /></Link></td>
                  <td className="muted">{formatDate(s.submittedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </main>
  );
}
