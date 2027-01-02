package com.amywhere.flight;

import com.amywhere.common.ApiException;
import com.amywhere.common.ErrorCode;
import com.amywhere.destination.Destination;
import java.util.Locale;

/** IATA city codes, e.g. BAK and IST. */
public record Route(String origin, String destination) {

    /** Checks an origin that came from outside. */
    public static Route of(String origin, Destination destination) {
        String code = checkOrigin(origin);
        if (destination.hasCode(code)) {
            throw ApiException.badRequest(
                    "origin", ErrorCode.SAME_ORIGIN_AND_DESTINATION, "Origin and destination are the same city");
        }
        return new Route(code, destination.getIata());
    }

    /** Returns the code in upper case. */
    public static String checkOrigin(String origin) {
        String code = origin.toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z]{3}")) {
            throw ApiException.badRequest("origin", ErrorCode.INVALID_INPUT, "Origin must be an IATA city code");
        }
        return code;
    }
}
