import { Link, NavLink } from 'react-router-dom';
import { useAuth } from '../auth';

export default function Navbar() {
  const { user, logout } = useAuth();
  return (
    <header className="nav">
      <Link to="/" className="brand">
        <svg width="20" height="20" viewBox="0 0 32 32" aria-hidden="true"><path d="M18 2 6 18h8l-2 12 12-16h-8z" fill="currentColor" /></svg>
        SkillSpike
      </Link>
      <nav className="nav-links">
        <NavLink to="/" end>Problems</NavLink>
        {user && <NavLink to="/rooms">Rooms</NavLink>}
        {user && <NavLink to="/dashboard">Dashboard</NavLink>}
        {user && <NavLink to="/submissions">Submissions</NavLink>}
        {user?.role === 'ADMIN' && <NavLink to="/admin">Admin</NavLink>}
      </nav>
      <div className="nav-right">
        {user ? (
          <>
            <span className="muted">{user.username}</span>
            <button className="btn ghost sm" onClick={logout}>Log out</button>
          </>
        ) : (
          <>
            <Link to="/login" className="btn ghost sm">Log in</Link>
            <Link to="/register" className="btn primary sm">Sign up</Link>
          </>
        )}
      </div>
    </header>
  );
}
