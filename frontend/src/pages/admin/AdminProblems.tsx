import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, invalidate } from '../../api';
import { DifficultyText } from '../../components/Badges';
import Spinner from '../../components/Spinner';
import type { ProblemListItem } from '../../types';

export default function AdminProblems() {
  const [items, setItems] = useState<ProblemListItem[] | null>(null);
  const [error, setError] = useState('');

  const load = () => {
    setError('');
    invalidate('/api/problems');
    api.problems({ size: 100, page: 0 }).then((p) => setItems(p.content)).catch((e) => setError(e.message));
  };
  useEffect(load, []);

  async function remove(p: ProblemListItem) {
    if (!confirm(`Delete "${p.title}"? This also deletes its test cases and all submissions.`)) return;
    try {
      await api.deleteProblem(p.id);
      load();
    } catch (e) {
      setError((e as Error).message);
    }
  }

  return (
    <main className="page">
      <div className="page-head">
        <h1>Admin · Problems</h1>
        <div className="row">
          <Link to="/admin/users" className="btn ghost sm">Manage users</Link>
          <Link to="/admin/problems/new" className="btn primary sm">New problem</Link>
        </div>
      </div>
      {error && <p className="alert">{error}</p>}
      {!items && !error && <Spinner />}
      {items && (
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>#</th><th>Title</th><th>Topic</th><th>Difficulty</th><th /></tr></thead>
            <tbody>
              {items.map((p) => (
                <tr key={p.id}>
                  <td className="muted">{p.id}</td>
                  <td><Link to={`/problems/${p.slug}`}>{p.title}</Link></td>
                  <td className="muted">{p.category}</td>
                  <td><DifficultyText d={p.difficulty} /></td>
                  <td className="right">
                    <Link to={`/admin/problems/${p.id}`} className="btn ghost sm">Edit</Link>{' '}
                    <button className="btn danger sm" onClick={() => remove(p)}>Delete</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </main>
  );
}
