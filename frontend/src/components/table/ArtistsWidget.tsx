import type { TopArtist } from '../../bridge/types/interlude';
import Table from './Table';

const columns = [
  { key: 'pic', label: '' },
  { key: 'artist', label: 'Artists' },
  { key: 'playcount', label: 'Plays' },
];

function ArtistsWidget({ artists }: { artists: TopArtist[] }) {
  const rows = artists.map((artist) => ({
    pic: artist.artworkUrl ? (
      <img className="h-12 w-12 object-cover" src={artist.artworkUrl} alt={artist.name} />
    ) : null,
    artist: artist.name,
    playcount: artist.playCount,
  }));

  return <Table rows={rows} columns={columns} />;
}

export default ArtistsWidget;
