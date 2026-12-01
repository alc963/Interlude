import type { TopTrack } from '../../bridge/types/interlude';
import Table from './Table';

const columns = [
  { key: 'rank', label: '' },
  { key: 'title', label: 'Title' },
  { key: 'artist', label: 'Artist(s)' },
  { key: 'album', label: 'Album' },
  { key: 'playcount', label: 'Plays' },
];

function TracksWidget({ tracks }: { tracks: TopTrack[] }) {
  const rows = tracks.map((track) => ({
    rank: track.rank,
    title: track.name,
    artist: track.artists.map((artist) => artist.name).join(', '),
    album: track.album ?? '',
    playcount: track.playCount,
  }));

  return <Table rows={rows} columns={columns} />;
}

export default TracksWidget;
