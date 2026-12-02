import { useState, type ReactNode } from "react";
import { Link } from "react-router";
import CollapsibleSection from "../components/CollapsibleSection";
import useFriends, { type Relationship } from "../hooks/useFriends";
import PageTitle from "../components/PageTitle";

const ACTION =
	"text-sm text-muted transition-colors hover:text-text disabled:opacity-50";
const PRIMARY_ACTION =
	"text-sm text-accent transition-colors hover:text-accent-hover disabled:opacity-50";

function UserList({ children }: { children: ReactNode }) {
	return <ul className="border-t border-line">{children}</ul>;
}

function UserRowItem({
	username,
	detail,
	children,
}: {
	username: string;
	detail?: string;
	children?: ReactNode;
}) {
	return (
		<li className="flex items-center justify-between gap-4 border-b border-line px-4 py-3">
			<span className="min-w-0 truncate">
				<Link
					to={`/users/${encodeURIComponent(username)}`}
					className="hover:text-accent"
				>
					{username}
				</Link>
				{detail && (
					<span className="ml-3 text-sm text-muted">{detail}</span>
				)}
			</span>
			<span className="flex shrink-0 gap-4">{children}</span>
		</li>
	);
}

function EmptyMessage({ children }: { children: ReactNode }) {
	return <p className="px-4 py-3 text-muted">{children}</p>;
}

function format_date(value: string | null) {
	return value ? new Date(value).toLocaleDateString() : "";
}

export default function Friends() {
	const {
		friends,
		requests,
		users,
		loading,
		error,
		relationship,
		send_request,
		accept,
		decline,
		cancel,
		remove,
	} = useFriends();
	const [search, set_search] = useState("");
  // used to disable actions with this id; hopefully prevents racing conditions
	const [acting_id, set_acting_id] = useState<number | null>(null);

	async function run_friendship_action(id: number, action: (id: number) => Promise<void>) {
		set_acting_id(id);
		try {
			await action(id);
		} finally {
			set_acting_id(null);
		}
	}

	function ActionButton(
		id: number,
		label: string,
		action: (id: number) => Promise<void>,
		primary = false,
	) {
		return (
			<button
				className={primary ? PRIMARY_ACTION : ACTION}
				disabled={acting_id === id}
				onClick={() => void run_friendship_action(id, action)}
			>
				{label}
			</button>
		);
	}

	function RelationshipAction(id: number, state: Relationship) {
		switch (state) {
			case "friend":
				return <span className="text-sm text-muted">Friends</span>;
			case "incoming":
				return ActionButton(id, "Accept", accept, true);
			case "outgoing":
				return ActionButton(id, "Requested", cancel);
			case "none":
				return ActionButton(id, "Add friend", send_request, true);
		}
	}

	const query = search.trim().toLowerCase();
	const matching_users = query
		? users.filter((user) => user.username.toLowerCase().includes(query))
		: users;
	const request_count = requests.incoming.length + requests.outgoing.length;

	return (
		<main>
			<PageTitle title="Friends" />
			<h1 className="mx-5 my-5 text-3xl font-bold">Friends</h1>
			<div style={{ paddingLeft: "10%", paddingRight: "10%" }}>
				{error && (
					<p className="mb-4" role="alert">
						{error}
					</p>
				)}
				{loading ? (
					<p>Loading friends...</p>
				) : (
					<div className="grid gap-8">
						<CollapsibleSection
							title={`Friends (${friends.length})`}
						>
							{friends.length === 0 ? (
								<EmptyMessage>No friends yet</EmptyMessage>
							) : (
								<UserList>
									{friends.map((friend) => (
										<UserRowItem
											key={friend.id}
											username={friend.username}
											detail={
												friend.since
													? `since ${format_date(friend.since)}`
													: undefined
											}
										>
											{ActionButton(
												friend.id,
												"Remove",
												remove,
											)}
										</UserRowItem>
									))}
								</UserList>
							)}
						</CollapsibleSection>

						<CollapsibleSection
							title={`Requests (${request_count})`}
						>
							{request_count === 0 ? (
								<EmptyMessage>No pending requests</EmptyMessage>
							) : (
								<UserList>
									{requests.incoming.map((request) => (
										<UserRowItem
											key={`in-${request.id}`}
											username={request.username}
											detail="wants to be friends"
										>
											{ActionButton(
												request.id,
												"Accept",
												accept,
												true,
											)}
											{ActionButton(
												request.id,
												"Decline",
												decline,
											)}
										</UserRowItem>
									))}
									{requests.outgoing.map((request) => (
										<UserRowItem
											key={`out-${request.id}`}
											username={request.username}
											detail="requested"
										>
											{ActionButton(
												request.id,
												"Cancel",
												cancel,
											)}
										</UserRowItem>
									))}
								</UserList>
							)}
						</CollapsibleSection>

						<CollapsibleSection title="Find Users">
							<input
								className="input mb-2"
								type="search"
								placeholder="Search by username"
								value={search}
								onChange={(event) =>
									set_search(event.target.value)
								}
								aria-label="Search users"
							/>
							{matching_users.length === 0 ? (
								<EmptyMessage>
									{query
										? "No users match that name."
										: "No other users yet."}
								</EmptyMessage>
							) : (
								<UserList>
									{matching_users.map((user) => (
										<UserRowItem
											key={user.id}
											username={user.username}
										>
											{RelationshipAction(
												user.id,
												relationship(user.id),
											)}
										</UserRowItem>
									))}
								</UserList>
							)}
						</CollapsibleSection>
					</div>
				)}
			</div>
		</main>
	);
}
