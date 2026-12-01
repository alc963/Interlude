import { useCallback } from 'react';
import { ApiBridge } from '../bridge/api_bridge';
import useApi from '../hooks/useApi';
import CollapsibleSection from './CollapsibleSection';
import Loadable from './Loadable';
import GenreWidget from './piechart/GenreWidget';
import MoodWidget from './piechart/MoodWidget';
import ArtistsWidget from './table/ArtistsWidget';
import RecommendationsWidget from './table/RecommendationsWidget';
import TracksWidget from './table/TracksWidget';
import TopArtistsInteractive from './TopArtistsInteractive';

const TOP_TABLE_ROWS = 10;
const INTERACTIVE_ARTISTS = 5;
const SUMMARY_LIMIT = 3;

type StatsViewProps = {
  // omit for the logged-in user's own stats; set to show another user's profile
  username?: string;
};

/**
 * A user's listening stats. Shared by the Dashboard (own stats) and friend profiles.
 * Owns all data loading and section titles; the widgets only render what they are given.
 * Sections that only make sense for yourself, like recommendations, are hidden for other users.
 */
export default function StatsView({ username }: StatsViewProps) {
  const isOwnProfile = username === undefined;

  const artists = useApi(useCallback(
    () => ApiBridge.top_artist_summaries({ limit: TOP_TABLE_ROWS, summaryLimit: SUMMARY_LIMIT }, username), [username]));
  const tracks = useApi(useCallback(() => ApiBridge.top_tracks({ limit: TOP_TABLE_ROWS }, username), [username]));
  const genres = useApi(useCallback(() => ApiBridge.top_genres(username), [username]));
  const moods = useApi(useCallback(() => ApiBridge.top_moods(username), [username]));
  const recommendations = useApi(useCallback(
    () => isOwnProfile ? ApiBridge.recommendations({ limit: TOP_TABLE_ROWS }) : Promise.resolve([]), [isOwnProfile]));

  return (
    <div style={{ paddingLeft: '10%', paddingRight: '10%' }}>
      <Loadable state={artists} what="top artists">
        {(summaries) => <TopArtistsInteractive data={summaries.slice(0, INTERACTIVE_ARTISTS)} />}
      </Loadable>
      <div className="mt-8 grid gap-8 md:grid-cols-2">
        <section>
          <h2 className="mx-2 my-1 text-xl font-bold">Top Genres</h2>
          <Loadable state={genres} what="top genres">
            {(data) => <GenreWidget genres={data} />}
          </Loadable>
        </section>
        <section>
          <h2 className="mx-2 my-1 text-xl font-bold">Top Moods</h2>
          <Loadable state={moods} what="top moods">
            {(data) => <MoodWidget moods={data} />}
          </Loadable>
        </section>
      </div>
      <div className="mt-8 grid gap-8">
        <CollapsibleSection title="Top Tracks">
          <Loadable state={tracks} what="top tracks">
            {(data) => <TracksWidget tracks={data} />}
          </Loadable>
        </CollapsibleSection>
        <CollapsibleSection title="Top Artists">
          <Loadable state={artists} what="top artists">
            {(summaries) => <ArtistsWidget artists={summaries.map((summary) => summary.artist)} />}
          </Loadable>
        </CollapsibleSection>
        {isOwnProfile && (
          <CollapsibleSection title="Recommended for You">
            <Loadable
              state={recommendations}
              what="recommendations"
              isEmpty={(data) => data.length === 0}
              empty="No recommendations yet. Listen to some music on Spotify and check back."
            >
              {(data) => <RecommendationsWidget tracks={data} />}
            </Loadable>
          </CollapsibleSection>
        )}
      </div>
    </div>
  );
}
