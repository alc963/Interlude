import StatsView from '../components/StatsView';
import useAuthenticated from '../hooks/useAuthenticated';
import PageTitle from '../components/PageTitle';

function Dashboard() {
  const { username } = useAuthenticated();
  return (
    <main>
      <PageTitle title="Dashboard" />
      <h1 className="mx-5 my-5 text-3xl font-bold">Welcome back<span className='text-accent'> {username}</span>!</h1>
      <StatsView />
    </main>
  );
}

export default Dashboard;
