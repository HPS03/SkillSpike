import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth';
import { HttpError } from '../api';

export default function Register() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ username: '', email: '', password: '' });
  const [error, setError] = useState('');
  const [fields, setFields] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError('');
    setFields({});
    try {
      await register(form.username, form.email, form.password);
      navigate('/', { replace: true });
    } catch (err) {
      setError((err as Error).message);
      if (err instanceof HttpError && err.fieldErrors) setFields(err.fieldErrors);
    } finally {
      setBusy(false);
    }
  }

  const set = (k: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [k]: e.target.value });

  return (
    <main className="auth">
      <form className="card auth-card" onSubmit={submit}>
        <h1>Create account</h1>
        <label>Username
          <input className="input" value={form.username} onChange={set('username')} autoComplete="username"
                 minLength={3} maxLength={30} required autoFocus />
          {fields.username && <small className="bad">{fields.username}</small>}
        </label>
        <label>Email
          <input className="input" type="email" value={form.email} onChange={set('email')} autoComplete="email" required />
          {fields.email && <small className="bad">{fields.email}</small>}
        </label>
        <label>Password <span className="muted">(at least 8 characters)</span>
          <input className="input" type="password" value={form.password} onChange={set('password')}
                 autoComplete="new-password" minLength={8} maxLength={72} required />
          {fields.password && <small className="bad">{fields.password}</small>}
        </label>
        {error && !Object.keys(fields).length && <p className="alert">{error}</p>}
        <button className="btn primary" disabled={busy}>{busy ? 'Creating…' : 'Sign up'}</button>
        <p className="muted">Already have an account? <Link to="/login">Log in</Link></p>
      </form>
    </main>
  );
}
