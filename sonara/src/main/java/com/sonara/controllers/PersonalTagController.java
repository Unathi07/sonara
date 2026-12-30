package com.sonara.controllers;

import com.sonara.services.PersonalTagService;
import com.sonara.services.PersonalTagService.TagResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api")
public class PersonalTagController {
    public record TagRequest(String name) { }
    public record TagSelectionRequest(List<Long> tagIds) { }

    private final PersonalTagService service;
    public PersonalTagController(PersonalTagService service) { this.service = service; }

    @GetMapping("/tags")
    public ResponseEntity<List<TagResponse>> list(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = service.list(page, size);
        return ResponseEntity.ok().header("X-Total-Count", Long.toString(result.total()))
                .header("X-Total-Pages", Long.toString((result.total() + size - 1) / size))
                .header("X-Page", Integer.toString(page)).header("X-Page-Size", Integer.toString(size))
                .body(result.tags());
    }

    @GetMapping("/tags/{id}")
    public TagResponse get(@PathVariable Long id) { return service.get(id); }

    @PostMapping("/tags")
    public ResponseEntity<TagResponse> create(@RequestBody TagRequest request) {
        var tag = service.create(request.name());
        return ResponseEntity.created(URI.create("/api/tags/" + tag.id())).body(tag);
    }

    @PutMapping("/tags/{id}")
    public TagResponse rename(@PathVariable Long id, @RequestBody TagRequest request) {
        return service.rename(id, request.name());
    }

    @DeleteMapping("/tags/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/entries/{id}/tags")
    public List<TagResponse> attached(@PathVariable Long id) { return service.forEntry(id); }

    @PutMapping("/entries/{id}/tags")
    public List<TagResponse> replace(@PathVariable Long id, @RequestBody TagSelectionRequest request) {
        return service.replaceForEntry(id, request.tagIds());
    }
}
