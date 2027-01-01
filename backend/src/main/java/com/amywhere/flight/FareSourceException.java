package com.amywhere.flight;

/** The fare source did not give a usable answer. This does not mean that there is no fare. */
class FareSourceException extends RuntimeException {

    FareSourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
