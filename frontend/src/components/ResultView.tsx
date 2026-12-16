import { Link } from 'react-router-dom';
import { StatusText, formatMemory, statusLabel } from './Badges';
import type { RunResponse, SubmissionDetail } from '../types';

export type Result =
  | { kind: 'run'; data: RunResponse }
  | { kind: 'submit'; data: SubmissionDetail }
  | { kind: 'error'; message: string };

export default function ResultView({ result, caseIdx, setCaseIdx }: { result: Result; caseIdx: number; setCaseIdx: (i: number) => void }) {
  if (result.kind === 'error') return <p className="alert">{result.message}</p>;

  if (result.kind === 'submit') {
    const s = result.data;
    return (
      <div>
        <h2 className="verdict"><StatusText status={s.status} /></h2>
        {s.status !== 'COMPILATION_ERROR' && (
          <p className="muted">
            {s.passedTests} / {s.totalTests} tests passed
            {s.status === 'ACCEPTED' && <> · Runtime {s.runtime} ms · Memory {formatMemory(s.memory)}</>}
          </p>
        )}
        {s.errorMessage && <pre className="error">{s.errorMessage}</pre>}
        {s.failedInput != null && (
          <div className="io-grid">
            <div className="io"><b>Input</b><pre>{s.failedInput}</pre></div>
            <div className="io"><b>Expected</b><pre>{s.failedExpected}</pre></div>
            <div className="io"><b>Your output</b><pre>{s.failedActual || ' '}</pre></div>
          </div>
        )}
        <Link to={`/submissions/${s.id}`} className="small">View submission</Link>
      </div>
    );
  }

  const r = result.data;
  if (r.status === 'COMPILATION_ERROR') {
    return <div><h2 className="verdict bad">Compilation Error</h2><pre className="error">{r.compileError}</pre></div>;
  }
  const c = r.cases[Math.min(caseIdx, r.cases.length - 1)];
  const custom = r.cases.length === 1 && r.cases[0].expected == null;
  return (
    <div>
      <h2 className="verdict">
        {custom ? <span className={r.status === 'ACCEPTED' ? 'ok' : 'bad'}>{r.status === 'ACCEPTED' ? 'Finished' : statusLabel(r.status)}</span>
          : <StatusText status={r.status} />}
        <span className="muted small"> Runtime {r.runtime} ms</span>
      </h2>
      {!custom && (
        <div className="case-tabs">
          {r.cases.map((x, i) => (
            <button key={i} className={`${i === caseIdx ? 'active' : ''} ${x.passed ? 'ok' : 'bad'}`} onClick={() => setCaseIdx(i)}>
              Case {i + 1}
            </button>
          ))}
        </div>
      )}
      {c && (
        <>
          <div className="io"><b>Input</b><pre>{c.input}</pre></div>
          <div className="io"><b>{custom ? 'Output' : 'Your output'}</b><pre>{c.actual || ' '}</pre></div>
          {!custom && <div className="io"><b>Expected</b><pre>{c.expected}</pre></div>}
          {c.error && <pre className="error">{c.error}</pre>}
        </>
      )}
    </div>
  );
}
