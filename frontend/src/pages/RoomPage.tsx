import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import * as Y from 'yjs';
import { WebsocketProvider } from 'y-websocket';
import { api, getToken, HttpError } from '../api';
import { useAuth } from '../auth';
import CollabEditor from '../components/CollabEditor';
import Markdown from '../components/Markdown';
import ResultView, { type Result } from '../components/ResultView';
import Spinner from '../components/Spinner';
import { DifficultyText } from '../components/Badges';
import type { ProblemDetail, Room } from '../types';
import { LANGUAGES, languageLabel } from '../languages';

const COLORS = ['#f5a524', '#30bced', '#6eeb83', '#ff6b9a', '#a78bfa', '#ffbc42', '#4ade80', '#f472b6', '#38bdf8', '#fb7185'];

function colorFor(name: string) {
  let h = 0;
  for (const c of name) h = (h * 31 + c.charCodeAt(0)) >>> 0;
  return COLORS[h % COLORS.length];
}

interface Peer { clientId: number; name: string; color: string }
interface RunState { status: 'idle' | 'running'; by?: string; startedAt?: number; result?: Result }

/** A run that has been "running" for this long is treated as abandoned (e.g. the runner closed the tab). */
const STALE_RUN_MS = 60_000;

export default function RoomPage() {
  const { code = '' } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [room, setRoom] = useState<Room | null>(null);
  const [problem, setProblem] = useState<ProblemDetail | null>(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.room(code)
      .then((r) => {
        setRoom(r);
        if (r.problemSlug) api.problem(r.problemSlug).then(setProblem).catch(() => {});
      })
      .catch((e) => setError(e.status === 404 ? 'This room does not exist.' : e.message));
  }, [code]);

  if (error) return <main className="page"><p className="alert">{error}</p><Link to="/rooms">Back to rooms</Link></main>;
  if (!room || !user) return <Spinner />;
  return <RoomWorkspace room={room} problem={problem} username={user.username} onLeave={() => navigate('/rooms')} />;
}

interface Shared {
  doc: Y.Doc;
  provider: WebsocketProvider;
  ytext: Y.Text;
  yinput: Y.Text;
  yrun: Y.Map<unknown>;
  ymeta: Y.Map<unknown>;
}

function RoomWorkspace(props: { room: Room; problem: ProblemDetail | null; username: string; onLeave: () => void }) {
  // One shared document per room: code, custom input and the latest run result.
  // Created inside an effect so it is always cleaned up with the component.
  const [shared, setShared] = useState<Shared | null>(null);
  useEffect(() => {
    const doc = new Y.Doc();
    const url = `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/collab`;
    const provider = new WebsocketProvider(url, props.room.code, doc, { params: { token: getToken() ?? '' } });
    setShared({
      doc, provider, ytext: doc.getText('code'), yinput: doc.getText('input'), yrun: doc.getMap('run'),
      ymeta: doc.getMap('meta'),
    });
    return () => {
      provider.destroy(); // removes our cursor for others immediately
      doc.destroy();
    };
  }, [props.room.code]);

  if (!shared) return <Spinner label="Joining room" />;
  return <Workspace key={shared.doc.guid} {...props} {...shared} />;
}

function Workspace({ room, problem, username, onLeave, doc, provider, ytext, yinput, yrun, ymeta }: {
  room: Room; problem: ProblemDetail | null; username: string; onLeave: () => void;
} & Shared) {
  const [status, setStatus] = useState<'connecting' | 'connected' | 'disconnected'>('connecting');
  const [synced, setSynced] = useState(false);
  const [closedReason, setClosedReason] = useState('');
  const [peers, setPeers] = useState<Peer[]>([]);
  const [input, setInput] = useState('');
  const [useCustom, setUseCustom] = useState(!room.problemId);
  const [run, setRun] = useState<RunState>({ status: 'idle' });
  const [caseIdx, setCaseIdx] = useState(0);
  const [copied, setCopied] = useState(false);
  const [notice, setNotice] = useState('');
  const [language, setLanguage] = useState(room.language || 'java');
  const [leftTab, setLeftTab] = useState<'problem' | 'people'>(room.problemId ? 'problem' : 'people');

  useEffect(() => {
    const color = colorFor(username);
    provider.awareness.setLocalStateField('user', { name: username, color, colorLight: color + '33' });

    const onStatus = ({ status: s }: { status: 'connecting' | 'connected' | 'disconnected' }) => setStatus(s);
    const onSync = (s: boolean) => setSynced(s);
    const onClose = (e: CloseEvent | null) => {
      const reasons: Record<number, string> = {
        4401: 'Your login expired. Please log in again.',
        4404: 'This room no longer exists.',
        4429: 'This room is full (10 people max).',
      };
      if (e && reasons[e.code]) {
        setClosedReason(reasons[e.code]);
        provider.disconnect(); // stop retrying
      }
    };
    const onPeers = () => {
      const list: Peer[] = [];
      provider.awareness.getStates().forEach((s, clientId) => {
        if (s.user) list.push({ clientId, name: s.user.name, color: s.user.color });
      });
      setPeers(list);
    };
    const onInput = () => setInput(yinput.toString());
    const onRun = () => setRun({ ...(yrun.toJSON() as RunState) });
    const onMeta = () => setLanguage(String(ymeta.get('language') ?? room.language ?? 'java'));

    provider.on('status', onStatus);
    provider.on('sync', onSync);
    provider.on('connection-close', onClose);
    provider.awareness.on('change', onPeers);
    yinput.observe(onInput);
    yrun.observe(onRun);
    ymeta.observe(onMeta);
    onPeers();
    return () => {
      provider.off('status', onStatus);
      provider.off('sync', onSync);
      provider.off('connection-close', onClose);
      provider.awareness.off('change', onPeers);
      yinput.unobserve(onInput);
      yrun.unobserve(onRun);
      ymeta.unobserve(onMeta);
    };
  }, [provider, yinput, yrun, ymeta, username, room.language]);

  // Once synced, take the room's language from the shared document.
  useEffect(() => {
    if (synced && ymeta.get('language')) setLanguage(String(ymeta.get('language')));
  }, [synced, ymeta]);

  /** Switches the language for everyone and loads that language's starter code. */
  async function changeLanguage(next: string) {
    if (next === language) return;
    if (!confirm(`Switch the room to ${languageLabel(next)}? This replaces the shared code with a ${languageLabel(next)} template for everyone.`)) return;
    let template = problem?.starterCodes?.[next];
    if (!template) template = (await api.languages()).find((l) => l.id === next)?.template ?? '';
    doc.transact(() => {
      ymeta.set('language', next);
      ytext.delete(0, ytext.length);
      ytext.insert(0, template!);
    });
  }

  function changeInput(v: string) {
    doc.transact(() => {
      yinput.delete(0, yinput.length);
      yinput.insert(0, v);
    });
  }

  const runningByOther = run.status === 'running' && Date.now() - (run.startedAt ?? 0) < STALE_RUN_MS;

  const execute = useCallback(async (kind: 'run' | 'submit') => {
    if (runningByOther || !synced) return;
    if (kind === 'run' && useCustom && !yinput.toString().trim() && !room.problemId) return;
    doc.transact(() => {
      yrun.set('status', 'running');
      yrun.set('by', username);
      yrun.set('startedAt', Date.now());
    });
    setNotice('');
    let result: Result;
    try {
      const source = ytext.toString();
      result = kind === 'run'
        ? { kind: 'run', data: await api.roomRun(room.code, source, language, useCustom ? yinput.toString() : undefined) }
        : { kind: 'submit', data: await api.roomSubmit(room.code, source, language) };
    } catch (e) {
      if (e instanceof HttpError && (e.status === 409 || e.status === 429)) {
        // Someone else's run won the race (or we clicked too fast): leave the shared state to them.
        setNotice((e as Error).message);
        return;
      }
      result = { kind: 'error', message: (e as Error).message };
    }
    // Everyone in the room sees the same result.
    doc.transact(() => {
      yrun.set('result', { ...result, by: username, kindLabel: kind, language } as unknown as Result);
      yrun.set('status', 'idle');
    });
    setCaseIdx(0);
  }, [runningByOther, synced, useCustom, yinput, ytext, yrun, doc, room.code, room.problemId, username, language]);

  async function copyLink() {
    try {
      await navigator.clipboard.writeText(location.href);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      prompt('Copy this link:', location.href);
    }
  }

  const resultBy = (run.result as unknown as { by?: string; kindLabel?: string; language?: string } | undefined);

  return (
    <div className="workspace">
      <section className="panel panel-left">
        <div className="tabs">
          {room.problemId && <button className={leftTab === 'problem' ? 'active' : ''} onClick={() => setLeftTab('problem')}>Problem</button>}
          <button className={leftTab === 'people' ? 'active' : ''} onClick={() => setLeftTab('people')}>
            People ({peers.length})
          </button>
        </div>
        <div className="panel-body">
          {leftTab === 'problem' && room.problemId ? (
            !problem ? <Spinner /> : (
              <article>
                <h1 className="problem-title">{problem.title}</h1>
                <div className="meta"><DifficultyText d={problem.difficulty} /><span className="chip">{problem.category}</span></div>
                <Markdown text={problem.description} />
                {problem.inputFormat && <><h3>Input</h3><pre className="plain">{problem.inputFormat}</pre></>}
                {problem.outputFormat && <><h3>Output</h3><pre className="plain">{problem.outputFormat}</pre></>}
                {problem.examples.map((ex, i) => (
                  <div key={i} className="example">
                    <h3>Example {i + 1}</h3>
                    <div className="io"><b>Input</b><pre>{ex.input}</pre></div>
                    <div className="io"><b>Output</b><pre>{ex.output}</pre></div>
                  </div>
                ))}
                {problem.constraints && <><h3>Constraints</h3><pre className="plain">{problem.constraints}</pre></>}
              </article>
            )
          ) : (
            <div>
              <h1 className="problem-title">{room.title}</h1>
              <p className="muted">Share the link below. Everyone in the room edits the same file and sees each other's cursors.</p>
              <div className="row">
                <input className="input mono" readOnly value={location.href} onFocus={(e) => e.target.select()} aria-label="Room link" />
                <button className="btn sm" onClick={copyLink}>{copied ? 'Copied!' : 'Copy link'}</button>
              </div>
              <h3>In this room</h3>
              <ul className="people">
                {peers.map((p) => (
                  <li key={p.clientId}>
                    <span className="dot" style={{ background: p.color }} />
                    {p.name}{p.name === username && <span className="muted"> (you)</span>}
                  </li>
                ))}
              </ul>
              {room.problemSlug && <p className="small"><Link to={`/problems/${room.problemSlug}`}>Open the problem on its own page</Link></p>}
            </div>
          )}
        </div>
      </section>

      <section className="panel panel-right">
        <div className="toolbar">
          <div className="row">
            <select className="input sm" value={language} onChange={(e) => changeLanguage(e.target.value)}
                    disabled={!synced} aria-label="Room language" title="Shared with everyone in the room">
              {LANGUAGES.map((l) => <option key={l.id} value={l.id}>{l.label}</option>)}
            </select>
            <span className={`conn ${status}`} title={status} />
            <span className="muted small">{closedReason ? 'Disconnected' : status === 'connected' ? (synced ? 'Live' : 'Syncing…') : 'Reconnecting…'}</span>
            <div className="avatars">
              {peers.slice(0, 6).map((p) => (
                <span key={p.clientId} className="avatar" style={{ background: p.color }} title={p.name}>{p.name.charAt(0).toUpperCase()}</span>
              ))}
            </div>
          </div>
          <div className="toolbar-actions">
            <button className="btn ghost sm" onClick={copyLink}>{copied ? 'Copied!' : 'Invite'}</button>
            <button className="btn sm" onClick={() => execute('run')} disabled={runningByOther || !synced} title="Ctrl/Cmd + Enter">
              {runningByOther ? `${run.by} is running…` : 'Run'}
            </button>
            {room.problemId && (
              <button className="btn primary sm" onClick={() => execute('submit')} disabled={runningByOther || !synced} title="Ctrl/Cmd + Shift + Enter">
                Submit
              </button>
            )}
            <button className="btn ghost sm" onClick={onLeave}>Leave</button>
          </div>
        </div>
        {closedReason && <p className="alert" style={{ margin: 8 }}>{closedReason}</p>}
        <div className="editor-wrap">
          {synced ? <CollabEditor ytext={ytext} awareness={provider.awareness} language={language} onRun={() => execute('run')} onSubmit={() => execute('submit')} />
            : <Spinner label="Joining room" />}
        </div>
        <div className="console">
          <div className="tabs"><button className="active">Console</button></div>
          <div className="console-body">
            {room.problemId && (
              <label className="check">
                <input type="checkbox" checked={useCustom} onChange={(e) => setUseCustom(e.target.checked)} />
                Run with custom input (otherwise Run uses the examples)
              </label>
            )}
            {useCustom && (
              <textarea className="input mono" rows={3} value={input} placeholder="Shared input: everyone sees and edits this"
                        onChange={(e) => changeInput(e.target.value)} spellCheck={false} aria-label="Shared custom input" />
            )}
            {notice && <p className="muted small">{notice}</p>}
            {runningByOther ? <Spinner label="Running" /> : run.result ? (
              <div className="shared-result">
                <p className="muted small">{resultBy?.kindLabel === 'submit' ? 'Submitted' : 'Run'} by {resultBy?.by} · {languageLabel(resultBy?.language)}</p>
                <ResultView result={run.result} caseIdx={caseIdx} setCaseIdx={setCaseIdx} />
              </div>
            ) : <p className="muted">Results appear here for everyone in the room.</p>}
          </div>
        </div>
      </section>
    </div>
  );
}
