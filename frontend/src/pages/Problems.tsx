import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api';
import { DifficultyText } from '../components/Badges';
import Pagination from '../components/Pagination';
import Spinner from '../components/Spinner';
import type { Page, ProblemListItem } from '../types';

export default function Problems() {
  const [params, setParams] = useSearchParams();
  const difficulty = params.get('difficulty') ?? '';
  const category = params.get('category') ?? '';
  const search = params.get('search') ?? '';
  const page = Number(params.get('page') ?? 0);

  const [data, setData] = useState<Page<ProblemListItem> | null>(null);
  const [categories, setCategories] = useState<string[]>([]);
  const [error, setError] = useState('');
  const [searchInput, setSearchInput] = useState(search);

  useEffect(() => {
    api.categories().then(setCategories).catch(() => {});
    // Warm up the problem page + editor code while the user is browsing the list.
    const warm = () => { import('./ProblemPage'); };
    const w = window as Window & { requestIdleCallback?: (cb: () => void) => number };
    if (w.requestIdleCallback) w.requestIdleCallback(warm); else setTimeout(warm, 1500);
  }, []);

  useEffect(() => {
    let alive = true;
    setError('');
    api.problems({ difficulty, category, search, page, size: 50 })
      .then((d) => alive && setData(d))
      .catch((e) => alive && setError(e.message));
    return () => { alive = false; };
  }, [difficulty, category, search, page]);

  // Debounced search box -> URL
  useEffect(() => {
    const t = setTimeout(() => { if (searchInput !== search) update({ search: searchInput }); }, 250);
    return () => clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchInput]);

  function update(changes: Record<string, string>) {
    const next = new URLSearchParams(params);
    for (const [k, v] of Object.entries(changes)) if (v) next.set(k, v); else next.delete(k);
    if (!('page' in changes)) next.delete('page');
    setParams(next, { replace: true });
  }

  return (
    <main className="page">
      <div className="page-head">
        <h1>Problems</h1>
        {data && <span className="muted">{data.totalElements} problems</span>}
      </div>
      <div className="filters">
        <input className="input" placeholder="Search problems" value={searchInput}
               onChange={(e) => setSearchInput(e.target.value)} aria-label="Search problems" />
        <select className="input" value={difficulty} onChange={(e) => update({ difficulty: e.target.value })} aria-label="Difficulty">
          <option value="">All difficulties</option>
          <option value="EASY">Easy</option>
          <option value="MEDIUM">Medium</option>
          <option value="HARD">Hard</option>
        </select>
        <select className="input" value={category} onChange={(e) => update({ category: e.target.value })} aria-label="Topic">
          <option value="">All topics</option>
          {categories.map((c) => <option key={c} value={c}>{c}</option>)}
        </select>
      </div>
      {error && <p className="alert">{error}</p>}
      {!data && !error && <Spinner />}
      {data && (
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr><th className="w-status">Status</th><th>Title</th><th className="hide-sm">Topic</th><th className="hide-sm">Acceptance</th><th>Difficulty</th></tr>
            </thead>
            <tbody>
              {data.content.map((p) => (
                <tr key={p.id}>
                  <td className="w-status">{p.solved ? <span className="ok" title="Solved">✓</span> : ''}</td>
                  <td>
                    {/* Prefetch on hover so the problem page opens instantly */}
                    <Link to={`/problems/${p.slug}`} onMouseEnter={() => api.problem(p.slug).catch(() => {})}
                          onFocus={() => api.problem(p.slug).catch(() => {})}>
                      {p.id}. {p.title}
                    </Link>
                  </td>
                  <td className="muted hide-sm">{p.category}</td>
                  <td className="muted hide-sm">{p.acceptanceRate.toFixed(1)}%</td>
                  <td><DifficultyText d={p.difficulty} /></td>
                </tr>
              ))}
              {data.content.length === 0 && (
                <tr><td colSpan={5} className="muted center">No problems match these filters.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={(p) => update({ page: String(p) })} />}
    </main>
  );
}
