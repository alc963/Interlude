import { group_top_slices } from './slices';
import type { TopMood } from '../../bridge/types/interlude';
import MusicPieChart from './MusicPieChart';

function MoodWidget({ moods }: { moods: TopMood[] }) {
  const slices = group_top_slices(moods.map((mood) => ({ name: mood.mood, value: mood.playCount })));
  if (slices.length === 0) return <p className="mx-2 text-muted">No moods yet. Listen to some music to see your mood breakdown.</p>;
  return <MusicPieChart data={slices} chartType='mood' />;
}

export default MoodWidget;
