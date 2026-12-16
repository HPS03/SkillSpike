import { useEffect, useState, type FormEvent } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { api, HttpError } from '../../api';
import Spinner from '../../components/Spinner';
import type { Difficulty, TestCase } from '../../types';
import { LANGUAGES } from '../../languages';

interface Form {
  title: string;
  slug: string;
  description: string;
  difficulty: Difficulty;
  category: string;
  constraints: string;
  inputFormat: string;
  outputFormat: string;
  starterCode: string;
  timeLimitMs: number;
  memoryLimitMb: number;
}

const EMPTY: Form = {
  title: '', slug: '', description: '', difficulty: 'EASY', category: '', constraints: '', inputFormat: '',
  outputFormat: '', starterCode: '', timeLimitMs: 2000, memoryLimitMb: 256,
};

export default function ProblemEditor() {
  const { id } = useParams();
  const isNew = !id;
  const navigate = useNavigate();
  const [form, setForm] = useState<Form>(EMPTY);
  const [tests, setTests] = useState<TestCase[]>([{ input: '', expectedOutput: '', sample: true, explanation: '' }]);
  const [loading, setLoading] = useState(!isNew);
  const [error, setError] = useState('');
  const [fields, setFields] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  /** Starters for languages other than Java (Java uses form.starterCode). */
  const [starters, setStarters] = useState<Record<string, string>>({});
  const [starterLang, setStarterLang] = useState('java');

  useEffect(() => {
    if (isNew) return;
    api.adminProblem(Number(id)).then(({ problem: p, testCases }) => {
      setForm({
        title: p.title, slug: p.slug, description: p.description, difficulty: p.difficulty, category: p.category,
        constraints: p.constraints ?? '', inputFormat: p.inputFormat ?? '', outputFormat: p.outputFormat ?? '',
        starterCode: p.starterCode ?? '', timeLimitMs: p.timeLimitMs, memoryLimitMb: p.memoryLimitMb,
      });
      setTests(testCases.map((t) => ({ ...t, explanation: t.explanation ?? '' })));
      setStarters(Object.fromEntries(Object.entries(p.starterCodes ?? {}).filter(([k]) => k !== 'java')));
    }).catch((e) => setError(e.message)).finally(() => setLoading(false));
  }, [id, isNew]);

  const set = <K extends keyof Form>(k: K, v: Form[K]) => setForm((f) => ({ ...f, [k]: v }));
  const setTest = (i: number, patch: Partial<TestCase>) => setTests((ts) => ts.map((t, j) => (j === i ? { ...t, ...patch } : t)));

  async function save(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError('');
    setFields({});
    setSaved(false);
    // Only keep starters that differ from the built-in templates.
    const templates = Object.fromEntries((await api.languages().catch(() => [])).map((l) => [l.id, l.template]));
    const starterCodes = Object.fromEntries(Object.entries(starters).filter(([k, v]) => v.trim() && v !== templates[k]));
    const body = { ...form, slug: form.slug || null, starterCodes, testCases: tests.map((t, i) => ({ ...t, orderIndex: i })) };
    try {
      const r = isNew ? await api.createProblem(body) : await api.updateProblem(Number(id), body);
      setSaved(true);
      if (isNew) navigate(`/admin/problems/${r.problem.id}`, { replace: true });
    } catch (err) {
      setError((err as Error).message);
      if (err instanceof HttpError && err.fieldErrors) setFields(err.fieldErrors);
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <Spinner />;

  const text = (k: keyof Form, label: string, rows = 3, mono = false) => (
    <label>{label}
      <textarea className={`input ${mono ? 'mono' : ''}`} rows={rows} value={form[k] as string}
                onChange={(e) => set(k, e.target.value as never)} spellCheck={!mono} />
      {fields[k] && <small className="bad">{fields[k]}</small>}
    </label>
  );

  return (
    <main className="page">
      <h1>{isNew ? 'New problem' : `Edit: ${form.title}`}</h1>
      <form className="editor-form" onSubmit={save}>
        <div className="grid-2">
          <label>Title
            <input className="input" value={form.title} onChange={(e) => set('title', e.target.value)} required />
            {fields.title && <small className="bad">{fields.title}</small>}
          </label>
          <label>Slug <span className="muted">(optional, made from the title)</span>
            <input className="input" value={form.slug} onChange={(e) => set('slug', e.target.value)} pattern="[a-z0-9\-]*" />
          </label>
          <label>Difficulty
            <select className="input" value={form.difficulty} onChange={(e) => set('difficulty', e.target.value as Difficulty)}>
              <option value="EASY">Easy</option><option value="MEDIUM">Medium</option><option value="HARD">Hard</option>
            </select>
          </label>
          <label>Topic
            <input className="input" value={form.category} onChange={(e) => set('category', e.target.value)} required placeholder="e.g. Arrays" />
          </label>
          <label>Time limit (ms)
            <input className="input" type="number" min={100} max={10000} value={form.timeLimitMs}
                   onChange={(e) => set('timeLimitMs', Number(e.target.value))} />
          </label>
          <label>Memory limit (MB)
            <input className="input" type="number" min={32} max={1024} value={form.memoryLimitMb}
                   onChange={(e) => set('memoryLimitMb', Number(e.target.value))} />
          </label>
        </div>
        {text('description', 'Description (Markdown)', 8)}
        <div className="grid-2">
          {text('inputFormat', 'Input format')}
          {text('outputFormat', 'Output format')}
        </div>
        {text('constraints', 'Constraints')}
        <label>Starter code (leave empty for the default template)
          <select className="input sm" value={starterLang} onChange={(e) => setStarterLang(e.target.value)} aria-label="Starter code language">
            {LANGUAGES.map((l) => <option key={l.id} value={l.id}>{l.label}</option>)}
          </select>
          <textarea className="input mono" rows={10} spellCheck={false}
                    value={starterLang === 'java' ? form.starterCode : starters[starterLang] ?? ''}
                    onChange={(e) => starterLang === 'java' ? set('starterCode', e.target.value)
                      : setStarters((m) => ({ ...m, [starterLang]: e.target.value }))} />
        </label>

        <h2>Test cases</h2>
        <p className="muted">Sample tests are shown to users as examples. Hidden tests are only used for judging.</p>
        {tests.map((t, i) => (
          <div key={i} className="card test-card">
            <div className="row between">
              <b>Test {i + 1}</b>
              <div className="row">
                <label className="check"><input type="checkbox" checked={t.sample} onChange={(e) => setTest(i, { sample: e.target.checked })} /> Sample</label>
                <button type="button" className="btn danger sm" onClick={() => setTests((ts) => ts.filter((_, j) => j !== i))}>Remove</button>
              </div>
            </div>
            <div className="grid-2">
              <label>Input<textarea className="input mono" rows={4} value={t.input} onChange={(e) => setTest(i, { input: e.target.value })} /></label>
              <label>Expected output<textarea className="input mono" rows={4} value={t.expectedOutput} onChange={(e) => setTest(i, { expectedOutput: e.target.value })} /></label>
            </div>
            {t.sample && (
              <label>Explanation (optional)
                <input className="input" value={t.explanation ?? ''} onChange={(e) => setTest(i, { explanation: e.target.value })} />
              </label>
            )}
          </div>
        ))}
        <button type="button" className="btn ghost" onClick={() => setTests((ts) => [...ts, { input: '', expectedOutput: '', sample: false, explanation: '' }])}>
          + Add test case
        </button>

        {error && <p className="alert">{error}</p>}
        {saved && <p className="ok">Saved.</p>}
        <div className="row">
          <button className="btn primary" disabled={saving}>{saving ? 'Saving…' : 'Save problem'}</button>
          <button type="button" className="btn ghost" onClick={() => navigate('/admin')}>Back</button>
        </div>
      </form>
    </main>
  );
}
