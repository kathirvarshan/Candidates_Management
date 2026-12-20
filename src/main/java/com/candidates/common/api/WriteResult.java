package com.candidates.common.api;

import java.util.Map;

import com.candidates.common.error.ApiException;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * The result of one write, and also the shape of every error body:
 * code, details, message and status ("success" or "error").
 */
public record WriteResult(String code, Map<String, Object> details, String message, String status) {

    public static WriteResult success(String message, Map<String, Object> details) {
        return new WriteResult("SUCCESS", details, message, "success");
    }

    public static WriteResult error(ApiException e) {
        return new WriteResult(e.code().name(), e.details(), e.getMessage(), "error");
    }

    @JsonIgnore
    public boolean isSuccess() {
        return "success".equals(status);
    }
}
