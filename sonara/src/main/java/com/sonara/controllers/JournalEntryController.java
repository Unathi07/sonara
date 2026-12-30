package com.sonara.controllers;

import com.sonara.requests.JournalEntryRequest;
import com.sonara.responses.JournalEntryResponse;
import com.sonara.services.JournalEntryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import java.util.List;

@RestController
@RequestMapping("/api/entries")
public class JournalEntryController {
    private final JournalEntryService service;
    public JournalEntryController(JournalEntryService service) { this.service = service; }
    @GetMapping
    public ResponseEntity<List<JournalEntryResponse>> list(@RequestParam(required = false) Long songId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate until,
            @RequestParam(name = "tagId", required = false) List<Long> tagIds,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        var entries = service.list(songId, q, from, until, tagIds, page, size);
        return ResponseEntity.ok().header("X-Total-Count", Long.toString(entries.getTotalElements()))
                .header("X-Total-Pages", Integer.toString(entries.getTotalPages()))
                .header("X-Page", Integer.toString(page)).header("X-Page-Size", Integer.toString(size)).body(entries.getContent());
    }
    @GetMapping("/{id}") public JournalEntryResponse get(@PathVariable Long id) { return service.get(id); }
    @PostMapping
    public ResponseEntity<JournalEntryResponse> create(@Valid @RequestBody JournalEntryRequest request) {
        var entry = service.create(request);
        return ResponseEntity.created(URI.create("/api/entries/" + entry.id())).body(entry);
    }
    @PutMapping("/{id}")
    public JournalEntryResponse update(@PathVariable Long id, @Valid @RequestBody JournalEntryRequest request) { return service.update(id, request); }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) { service.delete(id); return ResponseEntity.noContent().build(); }
}
