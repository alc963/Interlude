export type PieSlice = {
    name: string;
    value: number;
};

export const OTHER_SLICE = 'Other';
export const TOP_SLICES = 4;

export function group_top_slices(slices: PieSlice[], top_count = TOP_SLICES): PieSlice[] {
    const sorted = slices
        .filter((slice) => slice.value > 0)
        .sort((a, b) => b.value - a.value);
    const top = sorted.slice(0, top_count);
    const other_total = sorted.slice(top_count).reduce((total, slice) => total + slice.value, 0);
    return other_total > 0 ? [...top, { name: OTHER_SLICE, value: other_total }] : top;
};
