package com.app.meridian.utils;

import java.util.Collection;

import com.app.meridian.exceptions.BadRequestException;

/** Small guard clauses so services read as rules instead of nested if-statements. */
public final class ValidationUtils {

    private ValidationUtils() {
    }

    public static void requireNonNull(Object value, String field) {
        if (value == null) {
            throw new BadRequestException(field + " is required");
        }
    }

    public static void requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(field + " is required");
        }
    }

    /** For partial updates: a field that is sent must not be blank, a field that is absent is left alone. */
    public static void requireNonBlankIfPresent(String value, String field) {
        if (value != null && value.isBlank()) {
            throw new BadRequestException(field + " is required");
        }
    }

    public static void requireNotEmpty(Collection<?> value, String field) {
        if (value == null || value.isEmpty()) {
            throw new BadRequestException(field + " must not be empty");
        }
    }

    public static void requireGreaterThanZero(Double value, String field) {
        requireNonNull(value, field);
        if (value.isNaN() || value.isInfinite() || value <= 0) {
            throw new BadRequestException(field + " must be greater than zero");
        }
    }

    /** A positive amount of money with at most 2 decimal places and 10 integer digits. */
    public static java.math.BigDecimal requireMoney(java.math.BigDecimal value, String field) {
        requireNonNull(value, field);
        if (value.signum() <= 0) {
            throw new BadRequestException(field + " must be greater than zero");
        }
        java.math.BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() > 2) {
            throw new BadRequestException(field + " can have at most 2 decimal places");
        }
        if (stripped.precision() - stripped.scale() > 10) {
            throw new BadRequestException(field + " is too large");
        }
        return value.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }

    public static void requireInRange(Double value, double min, double max, String field) {
        requireNonNull(value, field);
        if (value.isNaN() || value < min || value > max) {
            throw new BadRequestException(field + " must be between " + (int) min + " and " + (int) max);
        }
    }

    public static void requireTrue(boolean condition, String message) {
        if (!condition) {
            throw new BadRequestException(message);
        }
    }

    public static String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
