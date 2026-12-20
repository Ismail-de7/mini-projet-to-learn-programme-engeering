package com.showroom.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Helper for monetary amounts: always 2 decimals, HALF_UP rounding. */
public final class Money {
    public static final BigDecimal ZERO = new BigDecimal("0.00");

    private Money() {
    }

    public static BigDecimal scale(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static String format(BigDecimal value) {
        return String.format(java.util.Locale.US, "%,.2f DZD", scale(value));
    }
}
