package com.sonara.exceptions;

import java.util.Map;

/** Public API error payload; never includes exception details or stack traces. */
public record ApiError(int status, String message, Map<String, String> errors) {
}
