package com.showroom.exception;

/** Thrown when a business rule of the showroom is violated (e.g. selling an unavailable vehicle). */
public class BusinessException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public BusinessException(String message) {
        super(message);
    }
}
