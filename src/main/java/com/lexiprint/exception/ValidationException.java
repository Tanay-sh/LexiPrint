package com.lexiprint.exception;

/** Bad input (HTTP 400). Unchecked, so ApiServlet can catch it in one place. */
public class ValidationException extends RuntimeException {
    public ValidationException(String message) {
        super(message);
    }
}
