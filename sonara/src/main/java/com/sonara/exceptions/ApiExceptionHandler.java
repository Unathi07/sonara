package com.sonara.exceptions;

import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Map;
import java.util.TreeMap;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new TreeMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        String type = exception.getParameter().getParameterType().getSimpleName();
        String message = type.equals("SongRequest") ? "Invalid song details"
                : type.equals("RegistrationRequest") || type.equals("DeleteAccountRequest")
                ? "Invalid account details" : type.equals("JournalEntryRequest") ? "Invalid journal entry" : "Invalid playlist details";
        return new ResponseEntity<>(new ApiError(400, message, errors), headers, status);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        String message = "Body must be valid JSON matching this endpoint's request fields and types. "
                + "Use ISO dates, supported cover presets and whole-number IDs/durations. "
                + "Do not supply server-owned IDs or unknown fields.";
        return new ResponseEntity<>(new ApiError(400, message, Map.of()), headers, status);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException exception, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        String field = exception instanceof MethodArgumentTypeMismatchException mismatch
                ? mismatch.getName() : "id";
        return new ResponseEntity<>(new ApiError(400, "Invalid numeric parameter",
                Map.of(field, "Use a whole number within the supported range")), headers, status);
    }

    @ExceptionHandler(InvalidSongQueryException.class)
    public ResponseEntity<ApiError> handleInvalidSongQuery(InvalidSongQueryException exception) {
        return ResponseEntity.badRequest().body(new ApiError(400, "Invalid song query",
                Map.of(exception.getField(), exception.getMessage())));
    }

    @ExceptionHandler(SongNotFoundException.class)
    public ResponseEntity<ApiError> handleSongNotFound(SongNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(404, exception.getMessage(), Map.of()));
    }

    @ExceptionHandler(PlaylistException.class)
    public ResponseEntity<ApiError> handlePlaylistFailure(PlaylistException exception) {
        int status = switch (exception.getReason()) {
            case INVALID -> 400;
            case MISSING -> 404;
            case CONFLICT -> 409;
        };
        return ResponseEntity.status(status).body(new ApiError(status, exception.getMessage(),
                Map.of(exception.getField(), exception.getMessage())));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataConflict(DataIntegrityViolationException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(409,
                "Change conflicts with existing data. Remove the song from its playlists and delete its journal entries before deleting it.", Map.of()));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        HttpStatus knownStatus = HttpStatus.resolve(status.value());
        String message = knownStatus == null ? "Request failed" : knownStatus.getReasonPhrase();
        return super.handleExceptionInternal(exception,
                new ApiError(status.value(), message, Map.of()), headers, status, request);
    }

    @ExceptionHandler(JournalEntryException.class)
    public ResponseEntity<ApiError> handleJournalFailure(JournalEntryException exception) {
        return ResponseEntity.status(exception.getStatus()).body(new ApiError(exception.getStatus(), exception.getMessage(), Map.of(exception.getField(), exception.getMessage())));
    }

    @ExceptionHandler(AccountException.class)
    public ResponseEntity<ApiError> handleAccountFailure(AccountException exception) {
        return ResponseEntity.status(exception.getStatus()).body(new ApiError(exception.getStatus(), exception.getMessage(), Map.of()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpectedException(Exception exception) {
        logger.error("Unexpected API failure", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError(500, "An unexpected error occurred", Map.of()));
    }
}
