package com.lexiprint.exception;

/** The word is not in the dictionary (HTTP 404). */
public class WordNotFoundException extends RuntimeException {
    public WordNotFoundException(String message) {
        super(message);
    }
}
