package com.sonara.controllers;

import com.sonara.models.Song;
import com.sonara.requests.SongRequest;
import com.sonara.services.SongService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Handles HTTP requests related to songs, such as retrieving, creating, and deleting songs.
 */

@RestController
@RequestMapping("/api/songs")
public class SongController {

    private final SongService songService;

    public SongController(SongService songService) {
        this.songService = songService;
    }

    @GetMapping
    public ResponseEntity<List<Song>> getAllSongs(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String genre,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var results = songService.searchSongs(q, genre, page, size);
        return ResponseEntity.ok()
                .header("X-Total-Count", Long.toString(results.getTotalElements()))
                .header("X-Total-Pages", Integer.toString(results.getTotalPages()))
                .header("X-Page", Integer.toString(page))
                .header("X-Page-Size", Integer.toString(size))
                .body(results.getContent());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Song> getSongById(@PathVariable Long id) {
        return ResponseEntity.ok(songService.getSongById(id));
    }

    @PostMapping
    public ResponseEntity<Song> createSong(@Valid @RequestBody SongRequest request) {
        Song savedSong = songService.createSong(toSong(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(savedSong);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSong(@PathVariable Long id) {
        songService.deleteSong(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<Song> updateSong(@PathVariable Long id, @Valid @RequestBody SongRequest request) {
        return ResponseEntity.ok(songService.updateSong(id, toSong(request)));
    }

    private Song toSong(SongRequest request) {
        return new Song(request.title(), request.artist(), request.genre(), request.durationSeconds());
    }
}
