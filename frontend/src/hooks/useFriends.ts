import { useCallback, useEffect, useState } from 'react';
import { ApiBridge } from '../bridge/api_bridge';
import type { FriendResponse, PendingRequestsResponse } from '../bridge/types/friends';
import type { UserResponse } from '../bridge/types/users';

export type Relationship = 'friend' | 'incoming' | 'outgoing' | 'none';

type FriendsData = {
    friends: FriendResponse[];
    requests: PendingRequestsResponse;
    users: UserResponse[];
};

function failed(result: unknown): result is Response {
    return result instanceof Response && !result.ok;
}

async function fetchFriendsData(): Promise<FriendsData> {
    const [friends, requests, users] = await Promise.all([
        ApiBridge.friends(),
        ApiBridge.friend_requests(),
        ApiBridge.users(),
    ]);
    if (friends instanceof Response || requests instanceof Response || users instanceof Response) {
        throw new Error('Failed to load friends');
    }
    return { friends, requests, users };
}

export default function useFriends() {
    const [friends, setFriends] = useState<FriendResponse[]>([]);
    const [requests, setRequests] = useState<PendingRequestsResponse>({ incoming: [], outgoing: [] });
    const [users, setUsers] = useState<UserResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);

    const apply = useCallback((data: FriendsData) => {
        setFriends(data.friends);
        setRequests(data.requests);
        setUsers(data.users);
    }, []);

    useEffect(() => {
        let isCurrent = true;
        fetchFriendsData()
            .then((data) => { if(isCurrent) apply(data); })
            .catch((reason) => { if(isCurrent) setError(reason instanceof Error ? reason.message : 'Failed to load friends'); })
            .finally(() => { if(isCurrent) setLoading(false); });
        return () => {
            isCurrent = false;
        };
    }, [apply]);

    const run = useCallback(async (action: () => Promise<unknown>, failure: string) => {
        setError(null);
        let result: unknown;
        try {
            result = await action();
        } catch {
            setError(`${failure}.`);
            return;
        }
        if(failed(result)) {
            setError(`${failure} (${result.status}).`);
            return;
        }
        await fetchFriendsData().then(apply).catch(() => setError('Failed to refresh friends.'));
    }, [apply]);

    const relationship = useCallback((user_id: number): Relationship => {
        if (friends.some(friend => friend.id === user_id)) return 'friend';
        if (requests.incoming.some(request => request.id === user_id)) return 'incoming';
        if (requests.outgoing.some(request => request.id === user_id)) return 'outgoing';
        return 'none';
    }, [friends, requests]);

    return {
        friends,
        requests,
        users,
        loading,
        error,
        relationship,
        send_request: (id: number) => run(() => ApiBridge.friend_request_send(id), 'Failed to send request'),
        accept: (id: number) => run(() => ApiBridge.friend_request_accept(id), 'Failed to accept request'),
        decline: (id: number) => run(() => ApiBridge.friend_request_decline(id), 'Failed to decline request'),
        cancel: (id: number) => run(() => ApiBridge.friend_request_cancel(id), 'Failed to cancel request'),
        remove: (id: number) => run(() => ApiBridge.friend_remove(id), 'Failed to remove friend'),
    };
}
