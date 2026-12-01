import useAuth from "../hooks/useAuth";
import PageTitle from '../components/PageTitle';

export default function Settings() {
	// a failed account load is reported by the layout
	const { user, error } = useAuth();

	return (
		<div className="mx-auto w-full max-w-md px-6 py-10">
			<PageTitle title="Settings" />
			<h1 className="mb-6 text-2xl font-bold">Settings</h1>
			{!user && !error && <p className="text-muted">Loading…</p>}
			{user && (
				<dl className="space-y-4">
					<div>
						<dt className="text-xs uppercase tracking-wide text-muted">
							Username
						</dt>
						<dd>{user.username}</dd>
					</div>
					<div>
						<dt className="text-xs uppercase tracking-wide text-muted">
							Email
						</dt>
						<dd>{user.email}</dd>
					</div>
					<div>
						<dt className="text-xs uppercase tracking-wide text-muted">
							Password
						</dt>
						{/* the server only stores a hash of the password rn */}
						<dd>••••••••</dd>
					</div>
				</dl>
			)}
		</div>
	);
}
