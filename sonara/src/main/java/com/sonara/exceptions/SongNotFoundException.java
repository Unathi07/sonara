package com.sonara.exceptions;

public class SongNotFoundException extends RuntimeException {
    public SongNotFoundException(Long id) {
        super("Song with ID " + id + " was not found");
    }
}
