package com.storefront.pricing.promo;

import com.storefront.pricing.money.Money;
import java.util.Optional;

/** Take a fixed amount off the whole cart once the (already discounted) total reaches a threshold. */
public record SpendThresholdOff(PromotionMeta meta, Money threshold, Money off) implements Promotion {

    @Override
    public Optional<Adjustment> evaluate(PricingView view) {
        if (view.netTotal().compareTo(threshold) < 0) {
            return Optional.empty();
        }
        return Adjustment.spread(meta.id(), off, view.lines(), l -> l.net().minor());
    }
}
