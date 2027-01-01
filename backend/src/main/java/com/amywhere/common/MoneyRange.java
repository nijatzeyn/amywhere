package com.amywhere.common;

/** Whole manats for one adult. */
public record MoneyRange(long min, long max, String currency) {

    public static MoneyRange azn(long min, long max) {
        return new MoneyRange(min, max, "AZN");
    }

    public MoneyRange plus(MoneyRange other) {
        return azn(min + other.min, max + other.max);
    }
}
