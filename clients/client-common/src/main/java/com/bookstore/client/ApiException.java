package com.bookstore.client;

/** A failed API call. Status 0 means the server could not be reached. */
public final class ApiException extends RuntimeException {
    private final int status;

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
