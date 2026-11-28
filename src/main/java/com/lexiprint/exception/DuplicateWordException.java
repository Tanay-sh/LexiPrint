package com.lexiprint.exception;

/** The word, category or profile already exists (HTTP 409). */
public class DuplicateWordException extends RuntimeException {
    public DuplicateWordException(String message) {
        super(message);
    }
}
