package org.example.exception;

import java.io.Serial;

public final class LibraryException extends RuntimeException {
    @Serial
    private static final long serialVersionUID = 1L;

    public LibraryException(String message) {
        super(message);
    }
}
