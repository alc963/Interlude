import { useEffect, useState, type ReactNode } from 'react';
import { ApiBridge } from '../../bridge/api_bridge';
import type { RecommendedTrack } from '../../bridge/types/interlude';
import Table from './Table';

type RecommendationsWidgetProps = {
  trackAmount?: number;
  hideTitle?: boolean; // for use inside a CollapsibleSection that already shows the title
};

type RecommendationRow = {
  pic: ReactNode;
  title: string;
  artist: string;
  album: string;
  mood: string;
  preview: ReactNode;
  link: ReactNode;
};

const columns = [
  { key: 'pic', label: '' },
  { key: 'title', label: 'Title' },
  { key: 'artist', label: 'Artist' },
  { key: 'album', label: 'Album' },
  { key: 'mood', label: 'Mood' },
  { key: 'preview', label: 'Preview' },
  { key: 'link', label: '' },
];

const MAX_ROWS = 10;

// TODO(backend): recommendations come from the iTunes catalog and carry no Spotify id,
// so this links to a Spotify search. Link to the track directly once the backend returns a Spotify URL.
function spotifySearchUrl(track: RecommendedTrack) {
  const query = [track.name, track.artist].filter(Boolean).join(' ');
  return `https://open.spotify.com/search/${encodeURIComponent(query)}`;
}

async function getRecommendations(limit: number): Promise<RecommendedTrack[]> {
  const tracks = await ApiBridge.recommendations({ limit });
  if (tracks instanceof Response) {
    throw new Error(`Failed to load recommendations (${tracks.status})`);
  }
  return tracks;
}

function RecommendationsWidget({ trackAmount = 10, hideTitle = false }: RecommendationsWidgetProps) {
  const [rows, setRows] = useState<RecommendationRow[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    const num = MAX_ROWS < trackAmount ? MAX_ROWS : trackAmount;

    getRecommendations(num).then((tracks) => {
      if (!cancelled) {
        setRows(
          tracks.map((track) => ({
            pic: track.artwork_url ? (
              <img className="h-12 w-12 object-cover" src={track.artwork_url} alt={`${track.album ?? track.name} cover`} />
            ) : null,
            title: track.name,
            artist: track.artist ?? '',
            album: track.album ?? '',
            mood: track.mood,
            preview: track.preview_url ? (
              <audio className="h-8 w-48" controls preload="none" src={track.preview_url} />
            ) : null,
            link: (
              <a
                href={spotifySearchUrl(track)}
                target="_blank"
                rel="noreferrer"
                className="text-sm text-accent hover:text-accent-hover"
              >
                Spotify
              </a>
            ),
          })),
        );
        setError(null);
      }
    }).catch(() => {
      if (!cancelled) {
        setError('Unable to load recommendations.');
      }
    });

    return () => {
      cancelled = true;
    };
  }, [trackAmount]);

  return (
    <section>
      {!hideTitle && <h2 className='mx-2 my-1 text-xl font-bold'>Recommended for You</h2>}
      {error ? <p role="alert">{error}</p>
        : rows === null ? <p>Loading recommendations...</p>
          : rows.length === 0 ? <p className="mx-2 text-muted">No recommendations yet. Listen to some music on Spotify and check back.</p>
            : <Table rows={rows} columns={columns} verticalAlign="middle" />}
    </section>
  );
}

export default RecommendationsWidget;
