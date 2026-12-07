package com.sonara.exceptions;

/** Expected playlist failures; only these deliberately public messages reach clients. */
public class PlaylistException extends RuntimeException {
    public enum Reason { INVALID, MISSING, CONFLICT }

    private final Reason reason;
    private final String field;

    public PlaylistException(Reason reason, String field, String message) {
        super(message);
        this.reason = reason;
        this.field = field;
    }

    public Reason getReason() { return reason; }
    public String getField() { return field; }
}
