export type Artist = {
    id?: string;
    name: string;
    artistArtUrl?: string;
};

export type Album = {
    id?: string;
    name: string;
    artists: Artist[];
    albumArtUrl?: string;
    playCount?: number;
};

export type Track = {
    id?: string;
    name: string;
    artists: Artist[];
    album: string;
    duration?: number;
    playCount?: number;
    rank?: number;
    albumArtUrl?: string;
};

export function getGenreColor(genre: string) {
    return genreColors[genre.toLowerCase()] ?? genreColors['fallbackColor'];
};

const genreColors: Record<string, string> = {
    'fallbackColor': '#808080',
    'other': '#4A4A55',
    'hip-hop/rap': '#06D6A0',
    'alternative': '#C77DFF',
    'r&b/soul': '#F15BB5',
    'dance': '#FF5DA2',
    'latin': '#F77F00',
    'singer/songwriter': '#E9C46A',
    'soundtrack': '#48CAE4',
    'metal': '#E63946',
    'classical': '#B5E48C',
    'reggae': '#2A9D8F',
    'k-pop': '#FFAFCC',
    'pop': '#FF6B6B',
    'rock': '#4ECDC4',
    'jazz': '#FFD166',
    'hip-hop': '#06D6A0',
    'indie rock': '#C77DFF',
    'electronic': '#5C7CFA',
    'country': '#F4A261',
    'folk': '#8D99AE',
    'blues': '#2EC4B6',
};

export type PieSlice = {
    name: string;
    value: number;
};

export const OTHER_MOOD = 'Other';
export const TOP_MOOD_SLICES = 4;

// Keeps the top `top_count` moods as their own slices and folds the rest into one "Other" slice,
// so the chart still sums to the user's total listens.
export function group_top_moods(moods: PieSlice[], top_count = TOP_MOOD_SLICES): PieSlice[] {
    const sorted = moods
        .filter((mood) => mood.value > 0)
        .sort((a, b) => b.value - a.value);
    const top = sorted.slice(0, top_count);
    const other_total = sorted.slice(top_count).reduce((total, mood) => total + mood.value, 0);
    return other_total > 0 ? [...top, { name: OTHER_MOOD, value: other_total }] : top;
};

export function getMoodColor(mood: string) {
    return moodColors[mood.toLowerCase()] ?? moodColors['fallbackColor'];
};

// Keys are the labels emitted by the backend MoodClassifier, lowercased.
// Hues follow the feel of the mood: reds are intense, pinks are dance, golds are groove, blues are chill, purples are dark.
const moodColors: Record<string, string> = {
    'fallbackColor': '#808080',
    'other': '#4A4A55',
    // intense
    'hard/aggressive': '#E63946',
    'energetic/rave': '#FF6B6B',
    'driving electronic': '#F77F00',
    'drum & bass': '#FF9F1C',
    'breakbeat/fast': '#FFB677',
    'techno/industrial': '#D62828',
    // dance
    'house/dance': '#FF5DA2',
    'disco/funk': '#F15BB5',
    'club/groovy': '#C9184A',
    // groove
    'upbeat/moderate': '#FFD166',
    'moderate groove': '#E9C46A',
    'midtempo groove': '#F4A261',
    'relaxed/moderate': '#B5E48C',
    // chill
    'ambient/chill': '#4CC9F0',
    'downtempo/relaxed': '#06D6A0',
    'ambient/atmospheric': '#48CAE4',
    'ambient/drone': '#5C7CFA',
    'atmospheric/textural': '#4895EF',
    'fast/atmospheric': '#2EC4B6',
    'minimal/sparse': '#8ECAE6',
    'low energy': '#A8DADC',
    // dark
    'melancholic/sad': '#7B2CBF',
    'downtempo/dark': '#5A189A',
    'techno/dark': '#9D4EDD',
    'dark house': '#C77DFF',
    // experimental
    'noise/experimental': '#8D99AE',
    'harsh noise/experimental': '#6C757D',
    'glitch/experimental': '#ADB5BD',
};
