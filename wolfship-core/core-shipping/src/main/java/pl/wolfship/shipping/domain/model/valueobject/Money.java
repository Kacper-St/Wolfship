package pl.wolfship.shipping.domain.model.valueobject;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Positive amount of money in a given currency, rounded half up to two decimal places. The currency is stored
 * as an upper-case ISO 4217 code.
 *
 * @param amount   positive amount
 * @param currency three-letter currency code
 */
@Embeddable
public record Money(

        @Column(name = "price", nullable = false)
        BigDecimal amount,

        @Column(name = "currency", length = 3, nullable = false)
        String currency
) {
    private static final String DEFAULT_CURRENCY = "PLN";
    private static final int SCALE = 2;

    public Money {
        if (amount == null) {
            throw new IllegalArgumentException("Amount is required");
        }
        amount = amount.setScale(SCALE, RoundingMode.HALF_UP);
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be positive, was: " + amount);
        }
        if (currency == null || currency.length() != 3) {
            throw new IllegalArgumentException("Currency must be a 3-letter code, was: " + currency);
        }
        currency = currency.toUpperCase(Locale.ROOT);
    }

    /**
     * Creates an amount in Polish zloty.
     *
     * @param amount positive amount
     * @return the amount in PLN
     * @throws IllegalArgumentException if the amount is missing or not positive
     */
    public static Money ofPln(BigDecimal amount) {
        return new Money(amount, DEFAULT_CURRENCY);
    }

    /**
     * Adds another amount in the same currency.
     *
     * @param other amount to add
     * @return a new amount equal to the sum
     * @throws IllegalArgumentException if the currencies differ
     */
    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(this.amount.add(other.amount), this.currency);
    }

    /**
     * Multiplies the amount. The result is rounded half up to two decimal places.
     *
     * @param factor positive multiplier
     * @return a new amount in the same currency
     * @throws IllegalArgumentException if the result is not positive
     */
    public Money multiply(BigDecimal factor) {
        return new Money(this.amount.multiply(factor), this.currency);
    }

    private void requireSameCurrency(Money other) {
        if (!this.currency.equals(other.currency)) {
            throw new IllegalArgumentException(
                    "Currency mismatch: " + this.currency + " vs " + other.currency);
        }
    }
}