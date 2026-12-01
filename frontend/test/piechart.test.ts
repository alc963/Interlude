import { describe, expect, test } from 'vitest';
import { getMoodColor } from '../src/components/piechart/colors';
import { OTHER_SLICE, group_top_slices } from '../src/components/piechart/slices';

describe("Mood chart", () => {
  test("group_top_slices keeps the top 4 and folds the rest into Other", () => {
    const moods = [
      { name: 'Low Energy', value: 1 },
      { name: 'Ambient/Chill', value: 40 },
      { name: 'House/Dance', value: 30 },
      { name: 'Disco/Funk', value: 5 },
      { name: 'Upbeat/Moderate', value: 50 },
      { name: 'Melancholic/Sad', value: 20 },
      { name: 'Techno/Dark', value: 4 },
    ];
    expect(group_top_slices(moods)).toEqual([
      { name: 'Upbeat/Moderate', value: 50 },
      { name: 'Ambient/Chill', value: 40 },
      { name: 'House/Dance', value: 30 },
      { name: 'Melancholic/Sad', value: 20 },
      { name: OTHER_SLICE, value: 10 },
    ]);
  });

  test("group_top_slices omits Other when there are 4 or fewer moods", () => {
    expect(group_top_slices([{ name: 'Ambient/Chill', value: 3 }, { name: 'House/Dance', value: 7 }])).toEqual([
      { name: 'House/Dance', value: 7 },
      { name: 'Ambient/Chill', value: 3 },
    ]);
  });

  test("group_top_slices drops empty moods and does not mutate its input", () => {
    const moods = [{ name: 'Ambient/Chill', value: 0 }, { name: 'House/Dance', value: 2 }];
    expect(group_top_slices(moods)).toEqual([{ name: 'House/Dance', value: 2 }]);
    expect(group_top_slices([])).toEqual([]);
    expect(moods[0].name).toBe('Ambient/Chill');
  });

  test("getMoodColor", () => {
    expect(getMoodColor('Ambient/Chill')).toBe(getMoodColor('ambient/chill'));
    expect(getMoodColor(OTHER_SLICE)).not.toBe(getMoodColor('not a mood'));
    expect(getMoodColor('not a mood')).toBe('#808080');
  });
});
