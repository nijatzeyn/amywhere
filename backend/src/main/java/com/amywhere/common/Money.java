package com.amywhere.common;

/** Whole manats for one adult. */
public record Money(long amount, String currency) {

    public static Money azn(long amount) {
        return new Money(amount, "AZN");
    }
}
