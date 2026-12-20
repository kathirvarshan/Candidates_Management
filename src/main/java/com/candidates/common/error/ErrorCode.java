package com.candidates.common.error;

import org.springframework.http.HttpStatus;

/** The error codes of the API, each with its default HTTP status and message. */
public enum ErrorCode {
    INVALID_DATA(HttpStatus.BAD_REQUEST, "invalid data"),
    MANDATORY_NOT_FOUND(HttpStatus.BAD_REQUEST, "required field not found"),
    NOT_ALLOWED(HttpStatus.BAD_REQUEST, "field cannot be changed"),
    DUPLICATE_DATA(HttpStatus.CONFLICT, "duplicate data"),
    CONFLICT(HttpStatus.CONFLICT, "the record was changed by someone else"),
    INVALID_QUERY(HttpStatus.BAD_REQUEST, "invalid criteria"),
    LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "limit exceeded"),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "invalid request"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "internal error");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
