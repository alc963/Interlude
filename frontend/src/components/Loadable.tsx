import type { ReactNode } from 'react';
import type { ApiState } from '../hooks/useApi';

type LoadableProps<T> = {
  state: ApiState<T>;
  what: string;
  isEmpty?: (data: T) => boolean;
  empty?: ReactNode;
  children: (data: T) => ReactNode;
};

export default function Loadable<T>({ state, what, isEmpty, empty, children }: LoadableProps<T>) {
  if (state.status === 'loading') return <p className="mx-2">Loading {what}...</p>;
  if (state.status === 'error') return <p className="mx-2" role="alert">Unable to load {what}.</p>;
  if (empty !== undefined && isEmpty?.(state.data)) return <p className="mx-2 text-muted">{empty}</p>;
  return <>{children(state.data)}</>;
}
