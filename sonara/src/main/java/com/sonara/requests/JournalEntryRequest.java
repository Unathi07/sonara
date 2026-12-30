package com.sonara.requests;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;

/** Audit timestamps and ownership cannot be supplied by the client. */
public record JournalEntryRequest(
        @NotNull(message = "Choose a song") @Positive(message = "Choose a valid song") Long songId,
        LocalDate entryDate,
        @Min(value = 1, message = "Rating must be between 1 and 5")
        @Max(value = 5, message = "Rating must be between 1 and 5") Integer rating,
        @Size(max = 2000, message = "Your note must be at most 2000 characters") String note,
        List<Long> tagIds) {
    @Override public String toString() { return "JournalEntryRequest[songId=" + songId + ", entryDate=" + entryDate + ", rating=" + rating + ", note=[redacted]]"; }
}
