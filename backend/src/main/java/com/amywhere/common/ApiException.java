package com.amywhere.common;

import org.springframework.http.HttpStatus;

/** A request the API refuses for a reason the client should know. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final transient ApiError body;

    private ApiException(HttpStatus status, ApiError body) {
        super(body.message());
        this.status = status;
        this.body = body;
    }

    public static ApiException badRequest(String field, ErrorCode code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, ApiError.invalidField(field, code, message));
    }

    public static ApiException notFound(ErrorCode code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, ApiError.of(code, message));
    }

    static ApiException tooManyRequests() {
        return new ApiException(
                HttpStatus.TOO_MANY_REQUESTS, ApiError.of(ErrorCode.RATE_LIMITED, "Too many requests"));
    }

    HttpStatus status() {
        return status;
    }

    public ApiError body() {
        return body;
    }
}
