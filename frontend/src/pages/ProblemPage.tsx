import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api';
import { LANGUAGES, languageLabel, preferredLanguage, setPreferredLanguage } from '../languages';
import { useAuth } from '../auth';
import CodeEditor from '../components/CodeEditor';
import Markdown from '../components/Markdown';
import Spinner from '../components/Spinner';
import { DifficultyText, StatusText, formatDate } from '../components/Badges';
import ResultView, { type Result } from '../components/ResultView';
import type { ProblemDetail, SubmissionSummary } from '../types';

// Java drafts keep the old key so existing drafts survive.
const draftKey = (slug: string, lang: string) => (lang === 'java' ? `skillspike.draft.${slug}` : `skillspike.draft.${slug}.${lang}`);

function loadDraft(slug: string, lang: string): string | null {
  try { return localStorage.getItem(draftKey(slug, lang)); } catch { return null; }
}


export default function ProblemPage() {
  const { slug = '' } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [problem, setProblem] = useState<ProblemDetail | null>(null);
  const [error, setError] = useState('');
  const [code, setCode] = useState('');
  const [language, setLanguage] = useState(preferredLanguage);
  const [leftTab, setLeftTab] = useState<'description' | 'submissions'>('description');
  const [bottomTab, setBottomTab] = useState<'testcase' | 'result'>('testcase');
  const [useCustom, setUseCustom] = useState(false);
  const [customInput, setCustomInput] = useState('');
  const [busy, setBusy] = useState<'' | 'run' | 'submit'>('');
  const [result, setResult] = useState<Result | null>(null);
  const [caseIdx, setCaseIdx] = useState(0);
  const [history, setHistory] = useState<SubmissionSummary[] | null>(null);
  const saveTimer = useRef<number>(undefined);

  useEffect(() => {
    let alive = true;
    setProblem(null);
    setResult(null);
    setError('');
    api.problem(slug)
      .then((p) => {
        if (!alive) return;
        setProblem(p);
        setCode(loadDraft(slug, language) ?? p.starterCodes?.[language] ?? p.starterCode);
        setCustomInput(p.examples[0]?.input ?? '');
      })
      .catch((e) => alive && setError(e.message));
    return () => { alive = false; };
  }, [slug]);

  useEffect(() => {
    if (leftTab !== 'submissions' || !problem || !user) return;
    api.problemSubmissions(problem.id).then((p) => setHistory(p.content)).catch(() => setHistory([]));
  }, [leftTab, problem, user, result]);

  const onCodeChange = useCallback((v: string) => {
    setCode(v);
    window.clearTimeout(saveTimer.current);
    saveTimer.current = window.setTimeout(() => {
      try { localStorage.setItem(draftKey(slug, language), v); } catch { /* storage unavailable */ }
    }, 400);
  }, [slug, language]);

  function changeLanguage(next: string) {
    if (!problem || next === language) return;
    window.clearTimeout(saveTimer.current);
    try { localStorage.setItem(draftKey(slug, language), code); } catch { /* storage unavailable */ }
    setLanguage(next);
    setPreferredLanguage(next);
    setCode(loadDraft(slug, next) ?? problem.starterCodes?.[next] ?? '');
    setResult(null);
  }

  const requireLogin = () => {
    if (!user) { navigate('/login', { state: { from: `/problems/${slug}` } }); return true; }
    return false;
  };

  const run = useCallback(async () => {
    if (!problem || busy || requireLogin()) return;
    setBusy('run');
    setBottomTab('result');
    try {
      const data = await api.run(problem.id, code, language, useCustom ? customInput : undefined);
      setResult({ kind: 'run', data });
      setCaseIdx(0);
    } catch (e) {
      setResult({ kind: 'error', message: (e as Error).message });
    } finally {
      setBusy('');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [problem, busy, code, language, useCustom, customInput, user]);

  const submit = useCallback(async () => {
    if (!problem || busy || requireLogin()) return;
    setBusy('submit');
    setBottomTab('result');
    try {
      const data = await api.submit(problem.id, code, language);
      setResult({ kind: 'submit', data });
      if (data.status === 'ACCEPTED') setProblem((p) => (p ? { ...p, solved: true } : p));
    } catch (e) {
      setResult({ kind: 'error', message: (e as Error).message });
    } finally {
      setBusy('');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [problem, busy, code, language, user]);

  async function practiceTogether() {
    if (!problem || requireLogin()) return;
    try {
      const room = await api.createRoom(problem.slug, undefined, language);
      navigate(`/rooms/${room.code}`);
    } catch (e) {
      setResult({ kind: 'error', message: (e as Error).message });
      setBottomTab('result');
    }
  }

  function reset() {
    if (!problem || !confirm('Reset the editor to the starter code? Your current code will be lost.')) return;
    setCode(problem.starterCodes?.[language] ?? problem.starterCode);
    try { localStorage.removeItem(draftKey(slug, language)); } catch { /* storage unavailable */ }
  }

  if (error) return <main className="page"><p className="alert">{error}</p><Link to="/">Back to problems</Link></main>;
  if (!problem) return <Spinner />;

  return (
    <div className="workspace">
      <section className="panel panel-left">
        <div className="tabs">
          <button className={leftTab === 'description' ? 'active' : ''} onClick={() => setLeftTab('description')}>Description</button>
          <button className={leftTab === 'submissions' ? 'active' : ''} onClick={() => setLeftTab('submissions')}>Submissions</button>
        </div>
        <div className="panel-body">
          {leftTab === 'description' ? (
            <article>
              <h1 className="problem-title">{problem.id}. {problem.title}</h1>
              <div className="meta">
                <DifficultyText d={problem.difficulty} />
                <span className="chip">{problem.category}</span>
                {problem.solved && <span className="ok">Solved ✓</span>}
                <span className="muted">Acceptance {problem.acceptanceRate.toFixed(1)}%</span>
              </div>
              <Markdown text={problem.description} />
              {problem.inputFormat && <><h3>Input</h3><pre className="plain">{problem.inputFormat}</pre></>}
              {problem.outputFormat && <><h3>Output</h3><pre className="plain">{problem.outputFormat}</pre></>}
              {problem.examples.map((ex, i) => (
                <div key={i} className="example">
                  <h3>Example {i + 1}</h3>
                  <div className="io"><b>Input</b><pre>{ex.input}</pre></div>
                  <div className="io"><b>Output</b><pre>{ex.output}</pre></div>
                  {ex.explanation && <p className="muted"><b>Explanation:</b> {ex.explanation}</p>}
                </div>
              ))}
              {problem.constraints && <><h3>Constraints</h3><pre className="plain">{problem.constraints}</pre></>}
              <p className="muted small">
                Time limit {problem.timeLimitMs} ms (Python ×3, JavaScript ×1.5) · Memory limit {problem.memoryLimitMb} MB
              </p>
            </article>
          ) : !user ? (
            <p className="muted"><Link to="/login">Log in</Link> to see your submissions.</p>
          ) : history === null ? <Spinner /> : history.length === 0 ? (
            <p className="muted">No submissions yet.</p>
          ) : (
            <table className="table compact">
              <thead><tr><th>Status</th><th>Runtime</th><th>Memory</th><th>When</th></tr></thead>
              <tbody>
                {history.map((s) => (
                  <tr key={s.id}>
                    <td><Link to={`/submissions/${s.id}`}><StatusText status={s.status} /></Link></td>
                    <td className="muted">{languageLabel(s.language)}</td>
                    <td className="muted">{s.runtime != null ? `${s.runtime} ms` : '—'}</td>
                    <td className="muted">{formatDate(s.submittedAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      </section>

      <section className="panel panel-right">
        <div className="toolbar">
          <select className="input sm" value={language} onChange={(e) => changeLanguage(e.target.value)} aria-label="Language">
            {LANGUAGES.map((l) => <option key={l.id} value={l.id}>{l.label}</option>)}
          </select>
          <div className="toolbar-actions">
            <button className="btn ghost sm" onClick={practiceTogether} title="Open a shared room for this problem">Practice together</button>
            <button className="btn ghost sm" onClick={reset} title="Reset to starter code">Reset</button>
            <button className="btn sm" onClick={run} disabled={!!busy} title="Ctrl/Cmd + Enter">
              {busy === 'run' ? 'Running…' : 'Run'}
            </button>
            <button className="btn primary sm" onClick={submit} disabled={!!busy} title="Ctrl/Cmd + Shift + Enter">
              {busy === 'submit' ? 'Judging…' : 'Submit'}
            </button>
          </div>
        </div>
        <div className="editor-wrap">
          <CodeEditor value={code} onChange={onCodeChange} onRun={run} onSubmit={submit} language={language} />
        </div>
        <div className="console">
          <div className="tabs">
            <button className={bottomTab === 'testcase' ? 'active' : ''} onClick={() => setBottomTab('testcase')}>Testcase</button>
            <button className={bottomTab === 'result' ? 'active' : ''} onClick={() => setBottomTab('result')}>Result</button>
          </div>
          <div className="console-body">
            {bottomTab === 'testcase' ? (
              <div>
                <label className="check">
                  <input type="checkbox" checked={useCustom} onChange={(e) => setUseCustom(e.target.checked)} />
                  Run with custom input (otherwise Run uses the examples)
                </label>
                {useCustom && (
                  <textarea className="input mono" rows={6} value={customInput}
                            onChange={(e) => setCustomInput(e.target.value)} spellCheck={false} />
                )}
              </div>
            ) : busy ? <Spinner label="Judging" /> : !result ? (
              <p className="muted">Run or submit your code to see results here.</p>
            ) : <ResultView result={result} caseIdx={caseIdx} setCaseIdx={setCaseIdx} />}
          </div>
        </div>
      </section>
    </div>
  );
}
