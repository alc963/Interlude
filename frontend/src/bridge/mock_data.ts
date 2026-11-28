import type { TopArtistsWithSummary, TopMoodsResponse } from './types/interlude';

const mockArtists = [
    { id: 'artist-1', name: 'Mira Vale', color: '264653' },
    { id: 'artist-2', name: 'King Gizzard & the Lizard Wizard', color: '2A9D8F' },
    { id: 'artist-3', name: 'Northbound', color: 'E76F51' },
    { id: 'artist-4', name: 'Solstice Arcade', color: '6D597A' },
    { id: 'artist-5', name: 'Juniper Static', color: '457B9D' },
] as const;

export const mockTopArtistSummary: TopArtistsWithSummary = mockArtists.map((mockArtist, artistIndex) => {
    const artist = {
        id: mockArtist.id,
        name: mockArtist.name,
        artworkUrl: `https://placehold.co/300x300/${mockArtist.color}/FFFFFF?text=${encodeURIComponent(mockArtist.name)}`,
        playCount: (5 - artistIndex) * 600,
    };
    const artistRef = { id: artist.id, name: artist.name };

    const albums = [1, 2, 3].map((albumNumber) => ({
        id: `album-${artistIndex + 1}-${albumNumber}`,
        name: `${mockArtist.name} Album ${albumNumber}`,
        artists: [artistRef],
        artworkUrl: `https://placehold.co/300x300/${mockArtist.color}/FFFFFF?text=${encodeURIComponent(`${mockArtist.name} Album ${albumNumber}`)}`,
        playCount: albumNumber * 291 - artistIndex * 21,
    }));

    const tracks = [1, 2, 3].map((trackNumber) => ({
        id: `track-${artistIndex + 1}-${trackNumber}`,
        name: `${mockArtist.name} Track ${trackNumber}`,
        artists: [artistRef],
        album: `${mockArtist.name} Album ${trackNumber}`,
        duration: 180 + trackNumber * 12,
        playCount: (5 - artistIndex) * 249 - trackNumber * 57,
        rank: trackNumber,
        artworkUrl: null,
    }));

    return { artist, tracks, albums };
});

// TODO(backend): remove once GET /me/top/moods exists (see MOCK_TOP_MOODS in api_bridge.ts)
export const mockTopMoods: TopMoodsResponse = [
    { mood: 'Upbeat/Moderate', playCount: 142 },
    { mood: 'Ambient/Chill', playCount: 97 },
    { mood: 'House/Dance', playCount: 81 },
    { mood: 'Melancholic/Sad', playCount: 54 },
    { mood: 'Moderate Groove', playCount: 33 },
    { mood: 'Disco/Funk', playCount: 21 },
    { mood: 'Techno/Dark', playCount: 17 },
    { mood: 'Downtempo/Relaxed', playCount: 12 },
    { mood: 'Energetic/Rave', playCount: 9 },
    { mood: 'Glitch/Experimental', playCount: 4 },
];
