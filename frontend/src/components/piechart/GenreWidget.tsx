import { useEffect, useState } from 'react';
import { ApiBridge } from '../../bridge/api_bridge';
import { group_top_moods, type PieSlice } from '../../bridge/types/music';
import type { TopGenresResponse } from '../../bridge/types/interlude';
import MusicPieChart from './MusicPieChart';

async function getTopGenres(username?: string): Promise<TopGenresResponse> {
  const genres = await ApiBridge.top_genres(username);
  if (genres instanceof Response) {
    throw new Error(`Failed to load top genres (${genres.status})`);
  }
  return genres;
}

function GenreWidget({ username }: { username?: string }) {
  const [slices, setSlices] = useState<PieSlice[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    getTopGenres(username).then((genres) => {
      if (!cancelled) {
        setSlices(group_top_moods(genres.map((genre) => ({ name: genre.genre, value: genre.playCount }))));
        setError(null);
      }
    }).catch(() => {
      if (!cancelled) {
        setError('Unable to load top genres.');
      }
    });

    return () => {
      cancelled = true;
    };
  }, [username]);

  if (error) return <p role="alert">{error}</p>;
  if (slices === null) return <p>Loading top genres...</p>;
  if (slices.length === 0) return <p className="text-muted">No genres yet. Listen to some music to see your genre breakdown.</p>;
  return <MusicPieChart data={slices} chartType='genre' />;
}

export default GenreWidget;
