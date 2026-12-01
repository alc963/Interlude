import { useEffect, useState } from 'react';

export type ApiState<T> =
    | { status: 'loading' }
    | { status: 'error' }
    | { status: 'success'; data: T };

type Settled<T> = { load: () => Promise<T | Response>; state: ApiState<T> };

export default function useApi<T>(load: () => Promise<T | Response>): ApiState<T> {
    const [settled, setSettled] = useState<Settled<T> | null>(null);

    useEffect(() => {
        let isCurrent = true;
        const settle = (state: ApiState<T>) => { if(isCurrent) setSettled({ load, state }); };
        load()
            .then((result) => settle(result instanceof Response ? { status: 'error' } : { status: 'success', data: result }))
            .catch(() => settle({ status: 'error' }));
        return () => {
            isCurrent = false;
        };
    }, [load]);

    return settled?.load === load ? settled.state : { status: 'loading' };
}
