import { useEffect, useState } from 'react';
import { ApiBridge } from '../../bridge/api_bridge';
import { group_top_moods, type PieSlice } from '../../bridge/types/music';
import type { TopMoodsResponse } from '../../bridge/types/interlude';
import MusicPieChart from './MusicPieChart';

async function getTopMoods(username?: string): Promise<TopMoodsResponse> {
  const moods = await ApiBridge.top_moods(username);
  if (moods instanceof Response) {
    throw new Error(`Failed to load top moods (${moods.status})`);
  }
  return moods;
}

function MoodWidget({ username }: { username?: string }) {
  const [slices, setSlices] = useState<PieSlice[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    getTopMoods(username).then((moods) => {
      if (!cancelled) {
        setSlices(group_top_moods(moods.map((mood) => ({ name: mood.mood, value: mood.playCount }))));
        setError(null);
      }
    }).catch(() => {
      if (!cancelled) {
        setError('Unable to load top moods.');
      }
    });

    return () => {
      cancelled = true;
    };
  }, [username]);

  if (error) return <p role="alert">{error}</p>;
  if (slices === null) return <p>Loading top moods...</p>;
  if (slices.length === 0) return <p className="text-muted">No moods yet. Listen to some music to see your mood breakdown.</p>;
  return <MusicPieChart data={slices} chartType='mood' />;
}

export default MoodWidget;
