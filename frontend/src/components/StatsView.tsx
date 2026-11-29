import CollapsibleSection from './CollapsibleSection';
import GenreWidget from './piechart/GenreWidget';
import MoodWidget from './piechart/MoodWidget';
import ArtistsWidget from './table/ArtistsWidget';
import RecommendationsWidget from './table/RecommendationsWidget';
import TracksWidget from './table/TracksWidget';
import TopArtistsInteractive from './TopArtistsInteractive';
import useTopArtistsSummary from '../hooks/useTopArtistsSummary';

const TOP_TABLE_ROWS = 10;

type StatsViewProps = {
  // omit for the logged-in user's own stats; set to show another user's profile
  username?: string;
};

/**
 * A user's listening stats. Shared by the Dashboard (own stats) and, later, friend profiles.
 * Sections that only make sense for yourself, like recommendations, are hidden for other users.
 */
export default function StatsView({ username }: StatsViewProps) {
  // TODO: pass `username` through to the hook and widgets once GET /users/:username/top/* exists.
  // Until then every section loads the logged-in user's data.
  const isOwnProfile = username === undefined;
  const { topArtistsSummary, loading, error } = useTopArtistsSummary();

  return (
    <div style={{ paddingLeft: '10%', paddingRight: '10%' }}>
      {topArtistsSummary ? (<TopArtistsInteractive data={topArtistsSummary} />) :
        loading ? (<p>Loading top artists...</p>)
          : error ? (<p role="alert">{error}</p>)
            : null}
      <div className="mt-8 grid gap-8 md:grid-cols-2">
        <section>
          <h2 className="mx-2 my-1 text-xl font-bold">Top Genres</h2>
          <GenreWidget />
        </section>
        <section>
          <h2 className="mx-2 my-1 text-xl font-bold">Top Moods</h2>
          <MoodWidget />
        </section>
      </div>
      <div className="mt-8 grid gap-8">
        <CollapsibleSection title="Top Tracks">
          <TracksWidget trackAmount={TOP_TABLE_ROWS} hideTitle />
        </CollapsibleSection>
        <CollapsibleSection title="Top Artists">
          <ArtistsWidget artistAmount={TOP_TABLE_ROWS} hideTitle />
        </CollapsibleSection>
        {isOwnProfile && (
          <CollapsibleSection title="Recommended for You">
            <RecommendationsWidget trackAmount={TOP_TABLE_ROWS} hideTitle />
          </CollapsibleSection>
        )}
      </div>
    </div>
  );
}
