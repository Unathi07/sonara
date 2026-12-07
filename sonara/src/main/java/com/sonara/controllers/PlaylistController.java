package com.sonara.controllers;

import com.sonara.requests.*;
import com.sonara.responses.PlaylistResponse;
import com.sonara.responses.PlaylistSummary;
import com.sonara.services.PlaylistService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/playlists")
public class PlaylistController {
    private final PlaylistService service;

    public PlaylistController(PlaylistService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<PlaylistSummary>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var results = service.list(page, size);
        return ResponseEntity.ok()
                .header("X-Total-Count", Long.toString(results.getTotalElements()))
                .header("X-Total-Pages", Integer.toString(results.getTotalPages()))
                .header("X-Page", Integer.toString(page))
                .header("X-Page-Size", Integer.toString(size))
                .body(results.getContent());
    }

    @GetMapping("/{id}")
    public PlaylistResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    public ResponseEntity<PlaylistResponse> create(@Valid @RequestBody PlaylistRequest request) {
        PlaylistResponse saved = service.create(request);
        return ResponseEntity.created(URI.create("/api/playlists/" + saved.id())).body(saved);
    }

    @PutMapping("/{id}")
    public PlaylistResponse update(@PathVariable Long id, @Valid @RequestBody PlaylistRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/songs")
    public ResponseEntity<PlaylistResponse> addSong(@PathVariable Long id,
                                                   @Valid @RequestBody PlaylistSongRequest request) {
        return ResponseEntity.status(201).body(service.addSong(id, request.songId()));
    }

    @DeleteMapping("/{id}/songs/{songId}")
    public ResponseEntity<Void> removeSong(@PathVariable Long id, @PathVariable Long songId) {
        service.removeSong(id, songId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/songs/order")
    public PlaylistResponse reorder(@PathVariable Long id, @Valid @RequestBody PlaylistOrderRequest request) {
        return service.reorder(id, request.songIds());
    }
}
