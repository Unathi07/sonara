package com.sonara.exceptions;

public class InvalidSongQueryException extends RuntimeException {
    private final String field;

    public InvalidSongQueryException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
