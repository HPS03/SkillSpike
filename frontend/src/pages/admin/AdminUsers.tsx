import { useEffect, useState } from 'react';
import { api } from '../../api';
import { useAuth } from '../../auth';
import { formatDate } from '../../components/Badges';
import Pagination from '../../components/Pagination';
import Spinner from '../../components/Spinner';
import type { Page, Role, User } from '../../types';

export default function AdminUsers() {
  const { user: me } = useAuth();
  const [page, setPage] = useState(0);
  const [data, setData] = useState<Page<User> | null>(null);
  const [error, setError] = useState('');

  const load = () => api.users(page).then(setData).catch((e) => setError(e.message));
  // eslint-disable-next-line react-hooks/exhaustive-deps
  useEffect(() => { load(); }, [page]);

  async function setRole(u: User, role: Role) {
    try { await api.setRole(u.id, role); load(); } catch (e) { setError((e as Error).message); }
  }

  async function remove(u: User) {
    if (!confirm(`Delete user "${u.username}" and all their submissions?`)) return;
    try { await api.deleteUser(u.id); load(); } catch (e) { setError((e as Error).message); }
  }

  return (
    <main className="page">
      <h1>Admin · Users</h1>
      {error && <p className="alert">{error}</p>}
      {!data && !error && <Spinner />}
      {data && (
        <div className="table-wrap">
          <table className="table">
            <thead><tr><th>#</th><th>Username</th><th>Email</th><th>Joined</th><th>Role</th><th /></tr></thead>
            <tbody>
              {data.content.map((u) => (
                <tr key={u.id}>
                  <td className="muted">{u.id}</td>
                  <td>{u.username}</td>
                  <td className="muted">{u.email}</td>
                  <td className="muted">{formatDate(u.createdAt)}</td>
                  <td>
                    <select className="input sm" value={u.role} disabled={u.id === me?.id}
                            onChange={(e) => setRole(u, e.target.value as Role)} aria-label={`Role of ${u.username}`}>
                      <option value="USER">User</option><option value="ADMIN">Admin</option>
                    </select>
                  </td>
                  <td className="right">
                    {u.id !== me?.id && <button className="btn danger sm" onClick={() => remove(u)}>Delete</button>}
                  </td>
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
