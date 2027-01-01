package com.amywhere.common;

/** Fixed list shared with the frontend, which translates each code into a message. */
public enum ErrorCode {
    INVALID_INPUT,
    DATE_IN_PAST,
    DATE_TOO_FAR,
    RETURN_BEFORE_DEPARTURE,
    TRIP_TOO_LONG,
    BUDGET_NOT_POSITIVE,
    CITIZENSHIP_REQUIRED,
    CITIZENSHIP_UNSUPPORTED,
    DESTINATION_NOT_FOUND,
    ORIGIN_NOT_FOUND,
    SAME_ORIGIN_AND_DESTINATION,
    RATE_LIMITED,
    INTERNAL
}
