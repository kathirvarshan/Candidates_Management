package com.candidates.common.error;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;

/**
 * The one exception type for errors the API reports to the client.
 * GlobalExceptionHandler turns it into the error body.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final HttpStatus status;
    private final Map<String, Object> details;

    public ApiException(ErrorCode code, HttpStatus status, String message, Map<String, Object> details) {
        super(message);
        this.code = code;
        this.status = status;
        this.details = details;
    }

    public ApiException(ErrorCode code, String message, Map<String, Object> details) {
        this(code, code.status(), message, details);
    }

    public ErrorCode code() {
        return code;
    }

    public HttpStatus status() {
        return status;
    }

    public Map<String, Object> details() {
        return details;
    }

    // ---- Factories for the common cases

    public static ApiException invalidData(String apiName, String expected) {
        return new ApiException(ErrorCode.INVALID_DATA, ErrorCode.INVALID_DATA.message(),
                detailsOf("api_name", apiName, "expected", expected));
    }

    public static ApiException mandatory(String apiName) {
        return new ApiException(ErrorCode.MANDATORY_NOT_FOUND, ErrorCode.MANDATORY_NOT_FOUND.message(),
                detailsOf("api_name", apiName));
    }

    public static ApiException notAllowed(String apiName) {
        return new ApiException(ErrorCode.NOT_ALLOWED, ErrorCode.NOT_ALLOWED.message(),
                detailsOf("api_name", apiName));
    }

    /** No record with the given id. Used by writes; reads return 204 instead. */
    public static ApiException notFound(String what) {
        return new ApiException(ErrorCode.INVALID_DATA, HttpStatus.NOT_FOUND, what + " not found",
                detailsOf("api_name", "id"));
    }

    public static ApiException limitExceeded(String what, int limit) {
        return new ApiException(ErrorCode.LIMIT_EXCEEDED, "too many " + what, detailsOf("limit", limit));
    }

    public static ApiException invalidRequest(String reason) {
        return new ApiException(ErrorCode.INVALID_REQUEST, ErrorCode.INVALID_REQUEST.message(),
                detailsOf("reason", reason));
    }

    /** Builds an ordered details map from alternating keys and values. */
    public static Map<String, Object> detailsOf(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keysAndValues.length; i += 2) {
            map.put(String.valueOf(keysAndValues[i]), keysAndValues[i + 1]);
        }
        return map;
    }
}
