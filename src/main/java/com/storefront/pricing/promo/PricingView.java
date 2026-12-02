package com.storefront.pricing.promo;

import com.storefront.pricing.money.Money;
import java.util.List;

/** What a promotion is allowed to see: the lines with their current (already discounted) net prices. */
public interface PricingView {
    String currency();

    List<LineView> lines();

    default Money netTotal() {
        Money sum = Money.zero(currency());
        for (LineView l : lines()) {
            sum = sum.plus(l.net());
        }
        return sum;
    }
}
