package com.candidates.common.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.candidates.common.api.WriteResult;
import com.candidates.common.logging.RequestLoggingFilter;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;

/** The only place that builds error responses. Every error has the same shape. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<WriteResult> handleApi(ApiException e) {
        return ResponseEntity.status(e.status()).body(WriteResult.error(e));
    }

    /** Malformed JSON, a wrong value type, or a field the API does not know. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<WriteResult> handleUnreadable(HttpMessageNotReadableException e) {
        String reason = "malformed JSON or wrong value type";
        if (e.getCause() instanceof UnrecognizedPropertyException unknown) {
            reason = "unknown field '" + unknown.getPropertyName() + "'";
        }
        return handleApi(ApiException.invalidRequest(reason));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<WriteResult> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return handleApi(ApiException.invalidData(e.getName(), "a valid value"));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<WriteResult> handleMissingParameter(MissingServletRequestParameterException e) {
        return handleApi(ApiException.mandatory(e.getParameterName()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<WriteResult> handleUnknownUrl(NoResourceFoundException e) {
        return handleApi(new ApiException(ErrorCode.INVALID_REQUEST, HttpStatus.NOT_FOUND, "unknown URL",
                ApiException.detailsOf()));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<WriteResult> handleMethod(HttpRequestMethodNotSupportedException e) {
        return handleApi(new ApiException(ErrorCode.INVALID_REQUEST, HttpStatus.METHOD_NOT_ALLOWED,
                "method not allowed", ApiException.detailsOf()));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<WriteResult> handleMediaType(HttpMediaTypeNotSupportedException e) {
        return handleApi(new ApiException(ErrorCode.INVALID_REQUEST, HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "content type must be application/json", ApiException.detailsOf()));
    }

    /** Anything unexpected. The cause goes to the log; the client gets only the request id. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<WriteResult> handleUnexpected(Exception e) {
        log.error("Unexpected error", e);
        return handleApi(new ApiException(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.message(),
                ApiException.detailsOf("request_id", MDC.get(RequestLoggingFilter.REQUEST_ID))));
    }
}
