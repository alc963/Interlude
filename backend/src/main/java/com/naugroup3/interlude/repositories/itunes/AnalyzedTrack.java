package com.naugroup3.interlude.repositories.itunes;

import com.naugroup3.interlude.entities.itunes.ITunesTrack;
import com.naugroup3.interlude.entities.itunes.ITunesTrackSampleMood;

// query result: a track together with its analysis
public record AnalyzedTrack(ITunesTrack track, ITunesTrackSampleMood mood) {}
