package com.sonara.requests;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Complete desired order, not a partial move; an empty playlist accepts an empty list. */
public record PlaylistOrderRequest(
        @NotNull(message = "Song IDs are required")
        @Size(max = 500, message = "Use at most 500 song IDs")
        List<@NotNull @Positive Long> songIds) {
}
