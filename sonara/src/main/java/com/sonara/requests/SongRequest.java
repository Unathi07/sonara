package com.sonara.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Fields clients may submit when creating or replacing a song. IDs are server-owned. */
public record SongRequest(
        @NotBlank(message = "Title must not be blank")
        @Size(max = 255, message = "Title must be at most 255 characters")
        String title,

        @NotBlank(message = "Artist must not be blank")
        @Size(max = 255, message = "Artist must be at most 255 characters")
        String artist,

        @Size(max = 255, message = "Genre must be at most 255 characters")
        String genre,

        @NotNull(message = "Duration is required")
        @Positive(message = "Duration must be greater than zero")
        Integer durationSeconds
) {
}
