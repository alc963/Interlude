import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { ApiBridge, JWT_LOCAL_STORAGE_KEY } from '../bridge/api_bridge';
import { local_storage_listen } from '../bridge/local_storage';
import type { MeResponse } from '../bridge/types/auth';
import { AuthContext, type AuthStatus } from './AuthContext';

// the only owner of auth state; everything else reads it through useAuth
export default function AuthProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>('loading');
  const [user, setUser] = useState<MeResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loggedOut, setLoggedOut] = useState(false);

  useEffect(() => {
    // bumped whenever the session changes, so results from an older session are dropped
    let version = 0;

    const signedOut = () => {
      version++;
      setStatus('unauthenticated');
      setUser(null);
      setError(null);
    };

    const signedIn = async () => {
      const current = ++version;
      setStatus('authenticated');
      setLoggedOut(false);
      const me = await ApiBridge.me().catch(() => null);
      if(current !== version) return;
      const failed = me === null || me instanceof Response;
      setUser(failed ? null : me);
      setError(failed ? 'Failed to load your account.' : null);
    };

    const restoreSession = async () => {
      const current = version;
      const restored = await ApiBridge.initialize();
      // a refresh or logout during initialize was already handled by the listener
      if(current !== version) return;
      if(restored) void signedIn();
      else signedOut();
    };

    const unlisten = local_storage_listen((key, value) => {
      if(key !== JWT_LOCAL_STORAGE_KEY) return;
      if(value === null) signedOut();
      else void signedIn();
    });
    void restoreSession();

    return () => {
      version++;
      unlisten();
    };
  }, []);

  const logout = useCallback(() => {
    setLoggedOut(true);
    ApiBridge.logout();
  }, []);

  const auth = useMemo(
    () => ({ status, user, error, loggedOut, logout }),
    [status, user, error, loggedOut, logout],
  );
  return <AuthContext value={auth}>{children}</AuthContext>;
}
