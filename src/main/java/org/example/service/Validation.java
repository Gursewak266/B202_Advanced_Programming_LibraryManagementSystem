package org.example.service;

import org.example.exception.LibraryException;

import java.util.Locale;

final class Validation {
    private Validation() {
    }

    static String text(String value, String label) {
        String cleaned = value.strip();
        if (cleaned.isEmpty() || cleaned.length() > 120 || cleaned.chars().anyMatch(Character::isISOControl)) {
            throw new LibraryException(label + " must contain 1 to 120 characters without control characters.");
        }
        return cleaned;
    }

    static String username(String value) {
        String cleaned = normalizeUsername(value);
        if (!cleaned.matches("[a-z0-9._-]{3,32}")) {
            throw new LibraryException("Username must contain 3 to 32 letters, digits, dots, dashes or underscores.");
        }
        return cleaned;
    }

    static String normalizeUsername(String value) {
        return value.strip().toLowerCase(Locale.ROOT);
    }
}
