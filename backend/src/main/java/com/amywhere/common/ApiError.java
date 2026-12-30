package com.amywhere.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;

/** Body of every error response. {@code message} is for logs, not for the screen. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(ErrorCode code, String message, Map<String, ErrorCode> fields) {

    public static ApiError of(ErrorCode code, String message) {
        return new ApiError(code, message, null);
    }

    public static ApiError invalidField(String field, String message) {
        return new ApiError(ErrorCode.INVALID_INPUT, message, Map.of(field, ErrorCode.INVALID_INPUT));
    }
}
