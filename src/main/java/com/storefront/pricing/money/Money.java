package com.storefront.pricing.money;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;

/**
 * An amount of money in minor units (cents). Never uses floating point.
 * All arithmetic is overflow-checked, and mixing currencies is an error.
 * Limitation: assumes a currency with 2 decimal places.
 */
public record Money(long minor, String currency) implements Comparable<Money> {

    public Money {
        Objects.requireNonNull(currency, "currency");
        if (!currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("currency must be a 3-letter ISO code: " + currency);
        }
    }

    public static Money zero(String currency) {
        return new Money(0, currency);
    }

    /** Parses a decimal string such as "1299.00". More than 2 decimal places is rejected, never rounded. */
    public static Money parse(String amount, String currency) {
        try {
            BigDecimal d = new BigDecimal(amount.trim()).setScale(2, RoundingMode.UNNECESSARY);
            return new Money(d.movePointRight(2).longValueExact(), currency);
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException("invalid amount '" + amount + "' (max 2 decimal places)", e);
        }
    }

    public Money plus(Money o) {
        requireSameCurrency(o);
        return new Money(Math.addExact(minor, o.minor), currency);
    }

    public Money minus(Money o) {
        requireSameCurrency(o);
        return new Money(Math.subtractExact(minor, o.minor), currency);
    }

    public Money times(long factor) {
        return new Money(Math.multiplyExact(minor, factor), currency);
    }

    /** Takes basisPoints/10000 of this amount, rounding half-to-even (banker's rounding). */
    public Money percent(int basisPoints) {
        long r = BigDecimal.valueOf(minor)
                .multiply(BigDecimal.valueOf(basisPoints))
                .divide(BigDecimal.valueOf(10_000), 0, RoundingMode.HALF_EVEN)
                .longValueExact();
        return new Money(r, currency);
    }

    public boolean isZero() {
        return minor == 0;
    }

    public boolean isNegative() {
        return minor < 0;
    }

    public Money min(Money o) {
        return compareTo(o) <= 0 ? this : o;
    }

    /**
     * Splits this amount across weights using the largest-remainder method, so the parts always
     * add up to exactly this amount (no cent is lost or invented). Ties go to the lower index.
     */
    public Money[] allocate(long[] weights) {
        if (weights.length == 0) {
            throw new IllegalArgumentException("weights must not be empty");
        }
        BigInteger totalWeight = BigInteger.ZERO;
        for (long w : weights) {
            if (w < 0) {
                throw new IllegalArgumentException("weights must not be negative");
            }
            totalWeight = totalWeight.add(BigInteger.valueOf(w));
        }
        if (totalWeight.signum() == 0) {
            throw new IllegalArgumentException("weights must not all be zero");
        }
        boolean negative = minor < 0;
        long abs = Math.absExact(minor);
        BigInteger total = BigInteger.valueOf(abs);

        int n = weights.length;
        long[] parts = new long[n];
        BigInteger[] remainders = new BigInteger[n];
        long assigned = 0;
        for (int i = 0; i < n; i++) {
            BigInteger[] qr = total.multiply(BigInteger.valueOf(weights[i])).divideAndRemainder(totalWeight);
            parts[i] = qr[0].longValueExact();
            remainders[i] = qr[1];
            assigned += parts[i];
        }
        long leftover = abs - assigned; // always < n
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.<Integer, BigInteger>comparing(i -> remainders[i]).reversed()
                .thenComparing(Comparator.naturalOrder()));
        for (int k = 0; k < leftover; k++) {
            parts[order[k]]++;
        }
        Money[] result = new Money[n];
        for (int i = 0; i < n; i++) {
            result[i] = new Money(negative ? -parts[i] : parts[i], currency);
        }
        return result;
    }

    @Override
    public int compareTo(Money o) {
        requireSameCurrency(o);
        return Long.compare(minor, o.minor);
    }

    /** Plain decimal such as "12.30" or "-0.05", without the currency. */
    public String toPlainString() {
        long abs = Math.abs(minor);
        return (minor < 0 ? "-" : "") + (abs / 100) + "." + String.format("%02d", abs % 100);
    }

    @Override
    public String toString() {
        return currency + " " + toPlainString();
    }

    private void requireSameCurrency(Money o) {
        if (!currency.equals(o.currency)) {
            throw new IllegalArgumentException("currency mismatch: " + currency + " vs " + o.currency);
        }
    }
}
