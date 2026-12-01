import { createContext } from 'react';
import type { MeResponse } from '../bridge/types/auth';

// 'loading' = the stored session hasn't been checked yet
export type AuthStatus = 'loading' | 'authenticated' | 'unauthenticated';

export type Auth = {
  status: AuthStatus;
  user: MeResponse | null;
  error: string | null;
  // true after an explicit logout, so guarded routes go home instead of to the login page
  loggedOut: boolean;
  logout: () => void;
};

export const AuthContext = createContext<Auth | null>(null);
