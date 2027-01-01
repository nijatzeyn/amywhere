package com.amywhere.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Turns exceptions into {@link ApiError}. Never echoes submitted values: they may hold a budget. */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler
    ResponseEntity<ApiError> handleApiException(ApiException e) {
        return ResponseEntity.status(e.status()).body(e.body());
    }

    @ExceptionHandler
    ResponseEntity<ApiError> handleMissingParameter(MissingServletRequestParameterException e) {
        return ResponseEntity.badRequest()
                .body(ApiError.invalidField(e.getParameterName(), "Required parameter is missing"));
    }

    @ExceptionHandler
    ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest()
                .body(ApiError.invalidField(e.getName(), "Parameter has an invalid value"));
    }

    /** Not logged, because the parser message can quote the body. */
    @ExceptionHandler
    ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest()
                .body(ApiError.of(ErrorCode.INVALID_INPUT, "Request body is not valid"));
    }

    @ExceptionHandler
    ResponseEntity<ApiError> handleOther(Exception e) {
        // Spring's own web exceptions (unknown path, wrong method...) carry their status.
        if (e instanceof ErrorResponse response && response.getStatusCode().is4xxClientError()) {
            HttpStatusCode status = response.getStatusCode();
            return ResponseEntity.status(status)
                    .headers(response.getHeaders())
                    .body(ApiError.of(ErrorCode.INVALID_INPUT, "Request is not supported"));
        }
        log.error("Unhandled exception", e);
        return ResponseEntity.internalServerError()
                .body(ApiError.of(ErrorCode.INTERNAL, "Unexpected error"));
    }
}
