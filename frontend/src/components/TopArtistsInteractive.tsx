import { useState } from "react";
import type { TopArtistSummariesResponse } from "../bridge/types/interlude";
import Table from "./table/Table";

const albumColumns = [
  { key: "rank", label: "" },
  { key: "art", label: "" },
  { key: "name", label: "Album" },
  { key: "playCount", label: "Play Count" },
];

const trackColumns = [
  { key: "rank", label: "" },
  { key: "name", label: "Track" },
  { key: "playCount", label: "Play Count" },
];

type TopArtistsInteractiveProps = {
  data: TopArtistSummariesResponse
};

export default function TopArtistsInteractive({ data }: TopArtistsInteractiveProps) {
  const [selected_index, set_selected_index] = useState(0);
  const selectedArtist = data[selected_index];

  const albumRows = selectedArtist?.albums.map((album, index) => ({
    rank: index + 1,
    art: album.artworkUrl ? (
      <img className="h-20 w-20 object-cover" src={album.artworkUrl} alt={`${album.name} cover`} />
    ) : null,
    name: album.name,
    playCount: album.playCount,
  })) ?? [];
  const trackRows = selectedArtist?.tracks.map((track, index) => ({
    rank: index + 1,
    name: track.name,
    playCount: track.playCount,
  })) ?? [];

  return (
    <div
      style={{ border: '3px #45556c dotted', borderRight: 'none', borderLeft: 'none' }}
      className="p-2 grid grid-cols-[max-content_minmax(0,1fr)]">
      <div>
        {data.map(({ artist }, index) => (
          <div key={artist.id} className="p-3 grid grid-cols-[min-content_150px_200px] gap-3 cursor-pointer" onClick={() => set_selected_index(index)}>
            <div className="relative flex items-center justify-center after:absolute after:-right-1.5 after:inset-y-0 after:w-px after:bg-slate-600 after:content-['']">
              <span className="text-2xl p-5">{index + 1}</span>
            </div>
            <div className="flex items-center justify-center" style={{ padding: '6px' }}>
              <span className="text-lg">{artist.name}</span>
            </div>
            <div>
              <img
                className={`max-w-none transition-[width] duration-300 ease-in-out motion-reduce:transition-none ${index === selected_index ? "w-50" : "w-22.5"}`}
                src={artist.artworkUrl ?? undefined}
                alt={`${artist.name} artist image`} />
            </div>
          </div>
        ))}
      </div>
      <div className="p-5 min-w-0 ">
        <section className="mb-8">
          <Table rows={albumRows} columns={albumColumns} verticalAlign="middle" />
        </section>
        <section>
          <Table rows={trackRows} columns={trackColumns} verticalAlign="middle" />
        </section>
      </div>
    </div>
  );
};