import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { StatusText, formatDate, formatMemory } from '../components/Badges';
import Pagination from '../components/Pagination';
import Spinner from '../components/Spinner';
import type { Page, SubmissionSummary } from '../types';
import { languageLabel } from '../languages';

export default function Submissions() {
  const [page, setPage] = useState(0);
  const [data, setData] = useState<Page<SubmissionSummary> | null>(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.mySubmissions(page).then(setData).catch((e) => setError(e.message));
  }, [page]);

  return (
    <main className="page">
      <h1>My submissions</h1>
      {error && <p className="alert">{error}</p>}
      {!data && !error && <Spinner />}
      {data && data.content.length === 0 && <p className="muted">No submissions yet. <Link to="/">Pick a problem</Link>.</p>}
      {data && data.content.length > 0 && (
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>When</th><th>Problem</th><th>Status</th><th className="hide-sm">Language</th><th>Tests</th><th>Runtime</th><th>Memory</th></tr></thead>
            <tbody>
              {data.content.map((s) => (
                <tr key={s.id}>
                  <td className="muted">{formatDate(s.submittedAt)}</td>
                  <td><Link to={`/problems/${s.problemSlug}`}>{s.problemTitle}</Link></td>
                  <td><Link to={`/submissions/${s.id}`}><StatusText status={s.status} /></Link></td>
                  <td className="muted hide-sm">{languageLabel(s.language)}</td>
                  <td className="muted">{s.passedTests ?? 0}/{s.totalTests ?? 0}</td>
                  <td className="muted">{s.runtime != null ? `${s.runtime} ms` : '—'}</td>
                  <td className="muted">{formatMemory(s.memory)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}
    </main>
  );
}
