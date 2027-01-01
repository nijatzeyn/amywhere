package com.amywhere.common;

/** A value, or the reason why there is none. Exactly one of the two is null. */
public record Maybe<T>(T value, Missing reason) {

    public static <T> Maybe<T> of(T value) {
        return new Maybe<>(value, null);
    }

    public static <T> Maybe<T> missing(Missing reason) {
        return new Maybe<>(null, reason);
    }
}
