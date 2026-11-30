import { useEffect, useState } from 'react';
import { useParams } from 'react-router';
import { ApiBridge } from '../bridge/api_bridge';
import StatsView from '../components/StatsView';
import PageTitle from '../components/PageTitle';

type ProfileState = 'loading' | 'found' | 'not_found' | 'error';

function UserProfileContent({ username }: { username: string }) {
  const [state, setState] = useState<ProfileState>('loading');

  useEffect(() => {
    let cancelled = false;
    ApiBridge.user_by_username(username).then((user) => {
      if(cancelled) return;
      if(user instanceof Response) setState(user.status === 404 ? 'not_found' : 'error');
      else setState('found');
    }).catch(() => { if(!cancelled) setState('error'); });
    
    return () => { cancelled = true; };
  }, [username]);

  return (
    <main>
      <PageTitle title={username} />
      <h1 className="mx-5 my-5 text-3xl font-bold">{username}</h1>
      {state === 'loading' && <p className="mx-5">Loading profile...</p>}
      {state === 'not_found' && <p className="mx-5" role="alert">User not found</p>}
      {state === 'error' && <p className="mx-5" role="alert">Unable to load this profile</p>}
      {state === 'found' && <StatsView username={username} />}
    </main>
  );
}

export default function UserProfile() {
  const { username = '' } = useParams();
  return <UserProfileContent key={username} username={username} />;
}
