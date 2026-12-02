package com.storefront.pricing.promo;

import com.storefront.pricing.money.Money;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Buy {@code buy} of a product, get {@code free} more free. For example buy 2 get 1 free. */
public record BuyXGetYFree(PromotionMeta meta, String sku, int buy, int free) implements Promotion {

    public BuyXGetYFree {
        if (buy < 1 || free < 1) {
            throw new IllegalArgumentException("buy and free must both be at least 1");
        }
    }

    @Override
    public Optional<Adjustment> evaluate(PricingView view) {
        Map<Integer, Money> discounts = new TreeMap<>();
        for (LineView l : view.lines()) {
            if (l.sku().equals(sku)) {
                long freeUnits = (long) (l.quantity() / (buy + free)) * free;
                Money d = l.unitPrice().times(freeUnits).min(l.net());
                if (d.minor() > 0) {
                    discounts.put(l.index(), d);
                }
            }
        }
        return discounts.isEmpty() ? Optional.empty() : Optional.of(new Adjustment(meta.id(), discounts));
    }
}
