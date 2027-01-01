package com.amywhere.flight;

/** The fare source did not give a usable answer. This does not mean that there is no fare. */
public class FareSourceException extends RuntimeException {

    public FareSourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
