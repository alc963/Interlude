import { describe, expect, test } from 'vitest';
import { OTHER_MOOD, getMoodColor, group_top_moods } from '../src/bridge/types/music';

describe("Mood chart", () => {
  test("group_top_moods keeps the top 4 and folds the rest into Other", () => {
    const moods = [
      { name: 'Low Energy', value: 1 },
      { name: 'Ambient/Chill', value: 40 },
      { name: 'House/Dance', value: 30 },
      { name: 'Disco/Funk', value: 5 },
      { name: 'Upbeat/Moderate', value: 50 },
      { name: 'Melancholic/Sad', value: 20 },
      { name: 'Techno/Dark', value: 4 },
    ];
    expect(group_top_moods(moods)).toEqual([
      { name: 'Upbeat/Moderate', value: 50 },
      { name: 'Ambient/Chill', value: 40 },
      { name: 'House/Dance', value: 30 },
      { name: 'Melancholic/Sad', value: 20 },
      { name: OTHER_MOOD, value: 10 },
    ]);
  });

  test("group_top_moods omits Other when there are 4 or fewer moods", () => {
    expect(group_top_moods([{ name: 'Ambient/Chill', value: 3 }, { name: 'House/Dance', value: 7 }])).toEqual([
      { name: 'House/Dance', value: 7 },
      { name: 'Ambient/Chill', value: 3 },
    ]);
  });

  test("group_top_moods drops empty moods and does not mutate its input", () => {
    const moods = [{ name: 'Ambient/Chill', value: 0 }, { name: 'House/Dance', value: 2 }];
    expect(group_top_moods(moods)).toEqual([{ name: 'House/Dance', value: 2 }]);
    expect(group_top_moods([])).toEqual([]);
    expect(moods[0].name).toBe('Ambient/Chill');
  });

  test("getMoodColor", () => {
    expect(getMoodColor('Ambient/Chill')).toBe(getMoodColor('ambient/chill'));
    expect(getMoodColor(OTHER_MOOD)).not.toBe(getMoodColor('not a mood'));
    expect(getMoodColor('not a mood')).toBe('#808080');
  });
});
