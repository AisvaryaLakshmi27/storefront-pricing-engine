package com.storefront.pricing.promo;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import com.storefront.pricing.money.Money;

/** X% off every product in a category. Each line is rounded on its own. */
public record CategoryPercentOff(PromotionMeta meta, String category, int basisPoints) implements Promotion {

    public CategoryPercentOff {
        if (basisPoints < 1 || basisPoints > 10_000) {
            throw new IllegalArgumentException("basisPoints must be between 1 and 10000");
        }
    }

    @Override
    public Optional<Adjustment> evaluate(PricingView view) {
        Map<Integer, Money> discounts = new TreeMap<>();
        for (LineView l : view.lines()) {
            if (l.category().equals(category)) {
                Money d = l.net().percent(basisPoints);
                if (d.minor() > 0) {
                    discounts.put(l.index(), d);
                }
            }
        }
        return discounts.isEmpty() ? Optional.empty() : Optional.of(new Adjustment(meta.id(), discounts));
    }
}
