import { group_top_slices } from './slices';
import type { TopGenre } from '../../bridge/types/interlude';
import MusicPieChart from './MusicPieChart';

function GenreWidget({ genres }: { genres: TopGenre[] }) {
  const slices = group_top_slices(genres.map((genre) => ({ name: genre.genre, value: genre.playCount })));
  if (slices.length === 0) return <p className="mx-2 text-muted">No genres yet. Listen to some music to see your genre breakdown.</p>;
  return <MusicPieChart data={slices} chartType='genre' />;
}

export default GenreWidget;
