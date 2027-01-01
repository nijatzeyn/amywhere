package com.amywhere.common;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.Optional;
import java.util.function.Function;

/** A value, or the reason why there is none. Exactly one of the two is null. */
public record Maybe<T>(T value, Missing reason) {

    public static <T> Maybe<T> of(T value) {
        return new Maybe<>(value, null);
    }

    public static <T> Maybe<T> missing(Missing reason) {
        return new Maybe<>(null, reason);
    }

    public static <T> Maybe<T> of(Optional<T> value, Missing reasonIfAbsent) {
        return value.map(Maybe::of).orElseGet(() -> missing(reasonIfAbsent));
    }

    public <R> Maybe<R> map(Function<T, R> mapper) {
        return value == null ? missing(reason) : of(mapper.apply(value));
    }

    @JsonIgnore
    public boolean isPresent() {
        return value != null;
    }
}
