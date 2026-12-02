package com.storefront.pricing.promo;

import com.storefront.pricing.money.Money;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.ToLongFunction;

/** The discount a promotion wants to give, split per cart line (key = line index). */
public record Adjustment(String promotionId, Map<Integer, Money> lineDiscounts) {

    public Adjustment {
        lineDiscounts = Collections.unmodifiableMap(new TreeMap<>(lineDiscounts));
    }

    /**
     * Spreads a total discount over target lines in proportion to weight, without losing a cent.
     * The total is capped at what the targets are still worth, so a line can never go below zero.
     */
    public static Optional<Adjustment> spread(String promotionId, Money total, List<LineView> targets,
                                              ToLongFunction<LineView> weight) {
        if (targets.isEmpty()) {
            return Optional.empty();
        }
        Money capacity = Money.zero(total.currency());
        long[] weights = new long[targets.size()];
        long weightSum = 0;
        for (int i = 0; i < targets.size(); i++) {
            capacity = capacity.plus(targets.get(i).net());
            weights[i] = weight.applyAsLong(targets.get(i));
            weightSum += weights[i];
        }
        Money amount = total.min(capacity);
        if (amount.minor() <= 0 || weightSum == 0) {
            return Optional.empty();
        }
        Money[] shares = amount.allocate(weights);
        Map<Integer, Money> result = new TreeMap<>();
        for (int i = 0; i < shares.length; i++) {
            if (shares[i].minor() > 0) {
                result.put(targets.get(i).index(), shares[i]);
            }
        }
        return result.isEmpty() ? Optional.empty() : Optional.of(new Adjustment(promotionId, result));
    }
}
