import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api';
import { formatDate } from '../components/Badges';
import Spinner from '../components/Spinner';
import type { Room } from '../types';

export default function Rooms() {
  const navigate = useNavigate();
  const [rooms, setRooms] = useState<Room[] | null>(null);
  const [joinCode, setJoinCode] = useState('');
  const [title, setTitle] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => { api.myRooms().then(setRooms).catch((e) => setError(e.message)); }, []);

  async function create(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      const r = await api.createRoom(undefined, title || undefined);
      navigate(`/rooms/${r.code}`);
    } catch (err) {
      setError((err as Error).message);
      setBusy(false);
    }
  }

  function join(e: FormEvent) {
    e.preventDefault();
    // Accept either a full link or just the code.
    const code = joinCode.trim().split('/').pop()?.toLowerCase() ?? '';
    if (code) navigate(`/rooms/${code}`);
  }

  return (
    <main className="page">
      <h1>Code together</h1>
      <p className="muted">
        Open a room, share the link, and edit the same file live with friends anywhere. Everyone sees each
        other's cursors, and every run executes in its own isolated sandbox.
        To practise a specific problem, open it and click <b>Practice together</b>.
      </p>
      {error && <p className="alert">{error}</p>}
      <div className="grid-2">
        <form className="card editor-form" onSubmit={create}>
          <h3>New blank room</h3>
          <input className="input" placeholder="Room name (optional)" value={title} onChange={(e) => setTitle(e.target.value)} maxLength={120} />
          <button className="btn primary" disabled={busy}>{busy ? 'Creating…' : 'Create room'}</button>
        </form>
        <form className="card editor-form" onSubmit={join}>
          <h3>Join a room</h3>
          <input className="input" placeholder="Paste a room link or code" value={joinCode} onChange={(e) => setJoinCode(e.target.value)} />
          <button className="btn" disabled={!joinCode.trim()}>Join</button>
        </form>
      </div>
      <h2>My rooms</h2>
      {!rooms && !error && <Spinner />}
      {rooms && rooms.length === 0 && <p className="muted">You have not created any rooms yet.</p>}
      {rooms && rooms.length > 0 && (
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>Room</th><th className="hide-sm">Problem</th><th>Last edited</th></tr></thead>
            <tbody>
              {rooms.map((r) => (
                <tr key={r.code}>
                  <td><Link to={`/rooms/${r.code}`}>{r.title}</Link></td>
                  <td className="muted hide-sm">{r.problemTitle ?? '—'}</td>
                  <td className="muted">{formatDate(r.updatedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </main>
  );
}
