package com.sonara.requests;
import jakarta.validation.constraints.*;
public record DeleteAccountRequest(@NotBlank @Size(max = 72) String password) {
    @Override public String toString() { return "DeleteAccountRequest[redacted]"; }
}
