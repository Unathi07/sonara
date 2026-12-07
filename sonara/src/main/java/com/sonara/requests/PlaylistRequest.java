package com.sonara.requests;

import com.sonara.models.CoverPreset;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** PUT replaces these details; it never changes song membership. */
public record PlaylistRequest(
        @NotBlank(message = "Name must not be blank")
        @Size(max = 120, message = "Name must be at most 120 characters") String name,
        @Size(max = 500, message = "Context must be at most 500 characters") String context,
        LocalDate startsOn,
        LocalDate endsOn,
        CoverPreset coverPreset) {
}
