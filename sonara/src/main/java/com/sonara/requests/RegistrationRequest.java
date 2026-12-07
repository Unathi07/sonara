package com.sonara.requests;
import jakarta.validation.constraints.*;
public record RegistrationRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 12, max = 72, message = "Use 12 to 72 characters, at most 72 UTF-8 bytes") String password) {
    @Override public String toString() { return "RegistrationRequest[redacted]"; }
}
