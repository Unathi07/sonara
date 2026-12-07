package com.sonara.responses;

import com.sonara.models.CoverPreset;
import com.sonara.models.Playlist;
import java.time.LocalDate;

/** List responses avoid loading every collection's songs. */
public record PlaylistSummary(Long id, String name, String context, LocalDate startsOn,
                              LocalDate endsOn, CoverPreset coverPreset, String coverUrl) {
    public static PlaylistSummary from(Playlist playlist) {
        return new PlaylistSummary(playlist.getId(), playlist.getName(), playlist.getContext(),
                playlist.getStartsOn(), playlist.getEndsOn(), playlist.getCoverPreset(),
                playlist.getCoverPreset().getCoverUrl());
    }
}
