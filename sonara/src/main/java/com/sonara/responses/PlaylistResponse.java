package com.sonara.responses;

import com.sonara.models.*;
import java.time.LocalDate;
import java.util.List;

/** Explicit DTOs avoid serializing JPA relationships or leaking playlist internals. */
public record PlaylistResponse(Long id, String name, String context, LocalDate startsOn,
                               LocalDate endsOn, CoverPreset coverPreset, String coverUrl,
                               List<Track> songs) {
    public record Track(Long membershipId, int position, SongDetails song) { }
    public record SongDetails(Long id, String title, String artist, String genre, Integer durationSeconds) { }

    public static PlaylistResponse from(Playlist playlist, List<PlaylistSong> memberships) {
        List<Track> tracks = memberships.stream().map(membership -> {
            Song song = membership.getSong();
            return new Track(membership.getId(), membership.getPosition(), new SongDetails(
                    song.getId(), song.getTitle(), song.getArtist(), song.getGenre(), song.getDurationSeconds()));
        }).toList();
        return new PlaylistResponse(playlist.getId(), playlist.getName(), playlist.getContext(),
                playlist.getStartsOn(), playlist.getEndsOn(), playlist.getCoverPreset(),
                playlist.getCoverPreset().getCoverUrl(), tracks);
    }
}
