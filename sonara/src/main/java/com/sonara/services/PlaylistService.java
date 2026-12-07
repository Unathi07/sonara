package com.sonara.services;

import com.sonara.exceptions.PlaylistException;
import com.sonara.exceptions.SongNotFoundException;
import com.sonara.models.*;
import com.sonara.requests.PlaylistRequest;
import com.sonara.responses.PlaylistResponse;
import com.sonara.responses.PlaylistSummary;
import com.sonara.security.CurrentAccount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static com.sonara.exceptions.PlaylistException.Reason.*;

@Service
@Transactional(readOnly = true)
public class PlaylistService {
    private static final int MAX_SONGS = 500;
    private final PlaylistRepository playlists;
    private final PlaylistSongRepository memberships;
    private final SongRepository songs;
    private final CurrentAccount current;

    public PlaylistService(PlaylistRepository playlists, PlaylistSongRepository memberships, SongRepository songs, CurrentAccount current) {
        this.playlists = playlists;
        this.memberships = memberships;
        this.songs = songs;
        this.current = current;
    }

    public Page<PlaylistSummary> list(int page, int size) {
        if (page < 0 || page > 1_000_000) {
            throw new PlaylistException(INVALID, "page", "Page must be between 0 and 1000000");
        }
        if (size < 1 || size > 100) {
            throw new PlaylistException(INVALID, "size", "Size must be between 1 and 100");
        }
        return playlists.findAllByOwnerId(current.id(), PageRequest.of(page, size, Sort.by("id").ascending()))
                .map(PlaylistSummary::from);
    }

    public PlaylistResponse get(Long id) {
        Playlist playlist = playlists.findByIdAndOwnerId(id, current.id()).orElseThrow(() -> missingPlaylist(id));
        return response(playlist);
    }

    @Transactional
    public PlaylistResponse create(PlaylistRequest request) {
        validatePeriod(request);
        Playlist playlist = new Playlist(request.name().strip(), cleanContext(request.context()),
                request.startsOn(), request.endsOn(), cover(request));
        playlist.setOwnerId(current.id());
        return PlaylistResponse.from(playlists.saveAndFlush(playlist), List.of());
    }

    @Transactional
    public PlaylistResponse update(Long id, PlaylistRequest request) {
        validatePeriod(request);
        Playlist playlist = locked(id);
        playlist.replaceDetails(request.name().strip(), cleanContext(request.context()),
                request.startsOn(), request.endsOn(), cover(request));
        return response(playlist);
    }

    @Transactional
    public void delete(Long id) {
        Playlist playlist = locked(id);
        memberships.deleteMemberships(id);
        playlists.delete(playlist);
    }

    @Transactional
    public PlaylistResponse addSong(Long id, Long songId) {
        Playlist playlist = locked(id);
        Song song = songs.findByIdAndOwnerId(songId, current.id()).orElseThrow(() -> new SongNotFoundException(songId));
        List<PlaylistSong> existing = memberships.findOrdered(id);
        if (existing.stream().anyMatch(member -> member.getSong().getId().equals(songId))) {
            throw new PlaylistException(CONFLICT, "songId", "Song is already in this playlist");
        }
        if (existing.size() >= MAX_SONGS) {
            throw new PlaylistException(CONFLICT, "songId", "A playlist can contain at most 500 songs");
        }
        memberships.saveAndFlush(new PlaylistSong(playlist, song, existing.size()));
        return response(playlist);
    }

    @Transactional
    public void removeSong(Long id, Long songId) {
        locked(id);
        List<PlaylistSong> existing = memberships.findOrdered(id);
        PlaylistSong removed = existing.stream().filter(member -> member.getSong().getId().equals(songId))
                .findFirst().orElseThrow(() -> new PlaylistException(MISSING, "songId", "Song is not in this playlist"));
        memberships.delete(removed);
        // Close the gap after removal. Stored positions always begin at zero.
        int nextPosition = 0;
        for (PlaylistSong member : existing) {
            if (member != removed) member.setPosition(nextPosition++);
        }
    }

    @Transactional
    public PlaylistResponse reorder(Long id, List<Long> songIds) {
        Playlist playlist = locked(id);
        List<PlaylistSong> existing = memberships.findOrdered(id);
        Map<Long, PlaylistSong> bySong = new HashMap<>();
        existing.forEach(member -> bySong.put(member.getSong().getId(), member));
        if (songIds.size() != existing.size() || new HashSet<>(songIds).size() != songIds.size()
                || !bySong.keySet().equals(new HashSet<>(songIds))) {
            throw new PlaylistException(INVALID, "songIds", "Provide every current song ID exactly once");
        }
        for (int position = 0; position < songIds.size(); position++) {
            bySong.get(songIds.get(position)).setPosition(position);
        }
        memberships.flush();
        return response(playlist);
    }

    private Playlist locked(Long id) {
        return playlists.findForUpdate(id, current.id()).orElseThrow(() -> missingPlaylist(id));
    }

    private PlaylistException missingPlaylist(Long id) {
        return new PlaylistException(MISSING, "id", "Playlist with ID " + id + " was not found");
    }

    private PlaylistResponse response(Playlist playlist) {
        return PlaylistResponse.from(playlist, memberships.findOrdered(playlist.getId()));
    }

    private void validatePeriod(PlaylistRequest request) {
        if (request.startsOn() != null && request.endsOn() != null
                && request.endsOn().isBefore(request.startsOn())) {
            throw new PlaylistException(INVALID, "endsOn", "End date must be on or after start date");
        }
    }

    private String cleanContext(String context) {
        return context == null || context.isBlank() ? null : context.strip();
    }

    private CoverPreset cover(PlaylistRequest request) {
        return request.coverPreset() == null ? CoverPreset.WARM_WAVES : request.coverPreset();
    }
}
