package com.sonara.requests;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PlaylistSongRequest(
        @NotNull(message = "Song ID is required")
        @Positive(message = "Song ID must be positive") Long songId) {
}
