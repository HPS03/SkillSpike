import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api';
import CodeEditor from '../components/CodeEditor';
import Spinner from '../components/Spinner';
import { StatusText, formatDate, formatMemory } from '../components/Badges';
import type { SubmissionDetail } from '../types';
import { languageLabel } from '../languages';

export default function SubmissionPage() {
  const { id } = useParams();
  const [s, setS] = useState<SubmissionDetail | null>(null);
  const [error, setError] = useState('');

  useEffect(() => { api.submission(Number(id)).then(setS).catch((e) => setError(e.message)); }, [id]);

  if (error) return <main className="page"><p className="alert">{error}</p></main>;
  if (!s) return <Spinner />;
  return (
    <main className="page">
      <p><Link to={`/problems/${s.problemSlug}`}>← {s.problemTitle}</Link></p>
      <h1><StatusText status={s.status} /></h1>
      <p className="muted">
        {formatDate(s.submittedAt)} · {s.passedTests ?? 0}/{s.totalTests ?? 0} tests
        · {s.runtime ?? 0} ms · {formatMemory(s.memory)} · {languageLabel(s.language)}
      </p>
      {s.errorMessage && <pre className="error">{s.errorMessage}</pre>}
      {s.failedInput != null && (
        <div className="io-grid">
          <div className="io"><b>Input</b><pre>{s.failedInput}</pre></div>
          <div className="io"><b>Expected</b><pre>{s.failedExpected}</pre></div>
          <div className="io"><b>Your output</b><pre>{s.failedActual || ' '}</pre></div>
        </div>
      )}
      <h3>Code</h3>
      <div className="card code-card"><CodeEditor value={s.code} readOnly language={s.language} /></div>
    </main>
  );
}
