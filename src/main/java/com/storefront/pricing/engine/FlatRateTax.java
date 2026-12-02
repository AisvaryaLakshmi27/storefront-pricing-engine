package com.storefront.pricing.engine;

import com.storefront.pricing.money.Money;

/** One tax rate for everything, in basis points (900 = 9.00%). Prices are tax-exclusive. */
public record FlatRateTax(int basisPoints) implements TaxPolicy {
    public FlatRateTax {
        if (basisPoints < 0 || basisPoints > 10_000) {
            throw new IllegalArgumentException("tax rate must be between 0 and 10000 basis points");
        }
    }

    @Override
    public Money taxOn(Money net) {
        return net.percent(basisPoints);
    }
}
