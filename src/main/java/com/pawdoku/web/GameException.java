package com.pawdoku.web;

import org.springframework.http.HttpStatus;

/** A domain error that maps to a clean JSON error response. */
public class GameException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public GameException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() { return status; }
    public String code() { return code; }
}
