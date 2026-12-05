package com.silentsignals.dao;

/** Thrown when a database operation fails. Unchecked, so callers are not forced to catch it. */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
