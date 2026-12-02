package com.storefront.pricing.engine;

import com.storefront.pricing.money.Money;

/** How tax is worked out from the discounted (net) amount. */
public interface TaxPolicy {
    Money taxOn(Money net);
}
