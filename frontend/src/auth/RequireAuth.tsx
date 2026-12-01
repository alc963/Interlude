import { Navigate, Outlet, useOutletContext } from 'react-router';
import useAuth from '../hooks/useAuth';

// route wrapper: its child routes only mount for a signed-in user
export default function RequireAuth() {
  const { status, loggedOut } = useAuth();
  const context = useOutletContext();

  if(status === 'loading') return <p className="px-6 py-4 text-muted">Loading...</p>;
  if(status === 'unauthenticated') return <Navigate to={loggedOut ? '/' : '/login'} replace />;
  return <Outlet context={context} />;
}
