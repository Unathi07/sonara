package com.sonara.responses;

import com.sonara.models.JournalEntry;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import com.sonara.services.PersonalTagService.TagResponse;

public record JournalEntryResponse(Long id, SongDetails song, LocalDate entryDate,
                                   Integer rating, String note, Instant createdAt, Instant updatedAt, List<TagResponse> tags) {
    public record SongDetails(Long id, String title, String artist) { }
    public static JournalEntryResponse from(JournalEntry entry, List<TagResponse> tags) {
        var song = entry.getSong();
        return new JournalEntryResponse(entry.getId(), new SongDetails(song.getId(), song.getTitle(), song.getArtist()),
                entry.getEntryDate(), entry.getRating(), entry.getNote(), entry.getCreatedAt(), entry.getUpdatedAt(), tags);
    }
}
