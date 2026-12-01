import type { ReactNode } from 'react';
import type { RecommendedTrack } from '../../bridge/types/interlude';
import Table from './Table';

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

// TODO(backend): recommendations come from the iTunes catalog and carry no Spotify id,
// so this links to a Spotify search. Link to the track directly once the backend returns a Spotify URL.
function spotifySearchUrl(track: RecommendedTrack) {
  const query = [track.name, track.artist].filter(Boolean).join(' ');
  return `https://open.spotify.com/search/${encodeURIComponent(query)}`;
}

function RecommendationsWidget({ tracks }: { tracks: RecommendedTrack[] }) {
  const rows: RecommendationRow[] = tracks.map((track) => ({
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
  }));

  return <Table rows={rows} columns={columns} verticalAlign="middle" />;
}

export default RecommendationsWidget;
