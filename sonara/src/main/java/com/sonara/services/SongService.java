package com.sonara.services;

import com.sonara.exceptions.SongNotFoundException;
import com.sonara.models.Song;
import com.sonara.models.SongRepository;
import com.sonara.security.CurrentAccount;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import com.sonara.exceptions.InvalidSongQueryException;

/**
 * Handles operations related to songs
 */

@Service
public class SongService {
    private final SongRepository songRepository;
    private final CurrentAccount current;

    public SongService(SongRepository songRepository, CurrentAccount current) {
        this.songRepository = songRepository;
        this.current = current;
    }

    public Page<Song> searchSongs(String q, String genre, int page, int size) {
        if (page < 0 || page > 1_000_000) {
            throw new InvalidSongQueryException("page", "Page must be between 0 and 1000000");
        }
        if (size < 1 || size > 100) {
            throw new InvalidSongQueryException("size", "Size must be between 1 and 100");
        }
        String query = normalize(q, "q");
        String category = normalize(genre, "genre");
        Long owner = current.id();
        Specification<Song> matches = (root, criteria, cb) -> {
            var text = query.isEmpty() ? cb.conjunction() : cb.or(
                    cb.like(cb.lower(root.get("title")), "%" + escapeLike(query) + "%", '!'),
                    cb.like(cb.lower(root.get("artist")), "%" + escapeLike(query) + "%", '!'));
            var genreMatch = category.isEmpty() ? cb.conjunction()
                    : cb.equal(cb.lower(cb.trim(root.get("genre"))), category);
            return cb.and(cb.equal(root.get("ownerId"), owner), text, genreMatch);
        };
        return songRepository.findAll(matches, PageRequest.of(page, size, Sort.by("id").ascending()));
    }

    private String normalize(String value, String field) {
        String result = value == null ? "" : value.strip();
        if (result.length() > 255) {
            throw new InvalidSongQueryException(field, "Use at most 255 characters");
        }
        return result.toLowerCase(Locale.ROOT);
    }

    private String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    public Song getSongById(Long id) {
        return songRepository.findByIdAndOwnerId(id, current.id()).orElseThrow(() -> new SongNotFoundException(id));
    }

    public Song createSong(Song song) {
        song.setOwnerId(current.id());
        return songRepository.save(song);
    }

    @Transactional
    public void deleteSong(Long id) {
        songRepository.delete(getSongById(id));
        // A referenced song must first be removed from its playlists; the FK protects concurrent requests too.
        songRepository.flush();
    }

    @Transactional
    public Song updateSong(Long id, Song updatedSong) {
        Song existingSong = getSongById(id);
        existingSong.setTitle(updatedSong.getTitle());
        existingSong.setArtist(updatedSong.getArtist());
        existingSong.setGenre(updatedSong.getGenre());
        existingSong.setDurationSeconds(updatedSong.getDurationSeconds());
        return songRepository.save(existingSong);
    }
}
