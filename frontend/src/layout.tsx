import { Link, NavLink, Outlet, useNavigate } from 'react-router'
import useAuth from './hooks/useAuth'
import useSpotifyStatus from './hooks/useSpotifyStatus'
import { ApiBridge } from './bridge/api_bridge'
import ProfileDropdown from './components/ProfileDropdown'

export default function Layout() {
  const { status, user, error, logout: endSession } = useAuth();
  const authenticated = status === 'authenticated';
  const spotify = useSpotifyStatus(authenticated);
  const navigate = useNavigate();

  function logout() {
    endSession();
    navigate('/');
  }

  return (
    <div className="flex min-h-screen flex-col">
      <nav className="flex items-center justify-between border-b border-line px-6 py-4">
        <NavLink to="/" className="text-lg font-bold tracking-tight text-accent">Interlude</NavLink>
        <div className="flex items-center gap-5">
          {status === 'unauthenticated' &&
          <>
            <NavLink
              to="/login"
              className={({ isActive }) =>
                `text-sm transition-colors ${isActive ? 'text-accent' : 'text-muted hover:text-text'}`
              }
            >
              Log in
            </NavLink>
            <Link to="/signup" className="btn-primary !px-4 !py-1.5 text-sm">Sign up</Link>
          </>}
          {authenticated &&
          <>
            {spotify === 'disconnected' && (
              <button onClick={() => ApiBridge.spotify_login()} className="btn-primary !px-4 !py-1.5 text-sm">
                Connect Spotify
              </button>
            )}
            <ProfileDropdown displayName={user?.username} onLogout={logout} />
          </>}
        </div>
      </nav>

      {error && <p className="px-6 py-2 text-sm text-muted" role="alert">{error}</p>}

      <main className="flex flex-1 flex-col">
        <Outlet context={{ spotify }} />
      </main>

      <footer className="border-t border-line px-6 py-4 text-center text-xs text-muted">
        &copy; {new Date().getFullYear()} Interlude
      </footer>
    </div>
  );
}
