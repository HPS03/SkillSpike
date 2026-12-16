import { lazy, Suspense, type ReactNode } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import Navbar from './components/Navbar';
import Spinner from './components/Spinner';
import { useAuth } from './auth';
import Problems from './pages/Problems';

// Route-level code splitting: each page (and the code editor) loads only when needed.
const ProblemPage = lazy(() => import('./pages/ProblemPage'));
const Login = lazy(() => import('./pages/Login'));
const Register = lazy(() => import('./pages/Register'));
const Dashboard = lazy(() => import('./pages/Dashboard'));
const Submissions = lazy(() => import('./pages/Submissions'));
const SubmissionPage = lazy(() => import('./pages/SubmissionPage'));
const Rooms = lazy(() => import('./pages/Rooms'));
const RoomPage = lazy(() => import('./pages/RoomPage'));
const AdminProblems = lazy(() => import('./pages/admin/AdminProblems'));
const ProblemEditor = lazy(() => import('./pages/admin/ProblemEditor'));
const AdminUsers = lazy(() => import('./pages/admin/AdminUsers'));

function RequireAuth({ children, admin = false }: { children: ReactNode; admin?: boolean }) {
  const { user, ready } = useAuth();
  const location = useLocation();
  if (!user && !ready) return <Spinner />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (admin && user.role !== 'ADMIN') return <Navigate to="/" replace />;
  return <>{children}</>;
}

export default function App() {
  return (
    <>
      <Navbar />
      <Suspense fallback={<Spinner />}>
        <Routes>
          <Route path="/" element={<Problems />} />
          <Route path="/problems/:slug" element={<ProblemPage />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/dashboard" element={<RequireAuth><Dashboard /></RequireAuth>} />
          <Route path="/submissions" element={<RequireAuth><Submissions /></RequireAuth>} />
          <Route path="/submissions/:id" element={<RequireAuth><SubmissionPage /></RequireAuth>} />
          <Route path="/rooms" element={<RequireAuth><Rooms /></RequireAuth>} />
          <Route path="/rooms/:code" element={<RequireAuth><RoomPage /></RequireAuth>} />
          <Route path="/admin" element={<RequireAuth admin><AdminProblems /></RequireAuth>} />
          <Route path="/admin/problems/new" element={<RequireAuth admin><ProblemEditor /></RequireAuth>} />
          <Route path="/admin/problems/:id" element={<RequireAuth admin><ProblemEditor /></RequireAuth>} />
          <Route path="/admin/users" element={<RequireAuth admin><AdminUsers /></RequireAuth>} />
          <Route path="*" element={<main className="page"><h1>Page not found</h1></main>} />
        </Routes>
      </Suspense>
    </>
  );
}
