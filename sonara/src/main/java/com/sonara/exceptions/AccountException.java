package com.sonara.exceptions;
public class AccountException extends RuntimeException {
    private final int status;
    public AccountException(int status, String message) { super(message); this.status = status; }
    public int getStatus() { return status; }
}
