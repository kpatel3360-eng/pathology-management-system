package com.equilym.lab.exception;

import org.springframework.http.HttpStatus;

public class LabException extends RuntimeException {
    private final HttpStatus status;
    public LabException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
    public HttpStatus getStatus() { return status; }
}
