import { useState, useEffect } from 'react';
import { ApiBridge, JWT_LOCAL_STORAGE_KEY } from '../bridge/api_bridge';
import { local_storage_listen } from '../bridge/local_storage';

export default function useAuthenticated() {
  const [authenticated, set_authenticated] = useState<boolean>(false);
  const [username, set_username] = useState<string>("");
  const [error, set_error] = useState<string | null>(null);

  useEffect(() => {
    let active = true;

    const syncAuth = async () => {
      if (typeof window === 'undefined') {
        set_authenticated(false);
        return;
      }

      const isAuthenticated = await ApiBridge.initialize();
      if (active) {
        set_authenticated(isAuthenticated);
        if(!isAuthenticated) {
          set_username("");
          set_error(null);
          return;
        }

        const me = await ApiBridge.me().catch(() => null);
        if(!active) return;
        if(me === null || me instanceof Response) {
          set_username("");
          set_error("Failed to load your account.");
          return;
        }
        set_username(me.username);
        set_error(null);
      }
    };

    void syncAuth();

    const unlisten = local_storage_listen((key) => {
      if (key === JWT_LOCAL_STORAGE_KEY) {
        void syncAuth();
      }
    });

    return () => {
      active = false;
      unlisten();
    };
  }, []);

  return { authenticated, username, error };
}