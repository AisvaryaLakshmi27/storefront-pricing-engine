package com.storefront.pricing.promo;

import com.storefront.pricing.money.Money;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * A set of products sold together for a fixed bundle price. The number of complete bundles in the cart is
 * the smallest (quantity / required) across the components. The saving is spread over the bundled lines.
 */
public record BundleDeal(PromotionMeta meta, Map<String, Integer> components, Money bundlePrice)
        implements Promotion {

    public BundleDeal {
        if (components.isEmpty()) {
            throw new IllegalArgumentException("a bundle needs at least one component");
        }
        components = Collections.unmodifiableMap(new TreeMap<>(components));
        for (int q : components.values()) {
            if (q < 1) {
                throw new IllegalArgumentException("bundle quantities must be at least 1");
            }
        }
    }

    @Override
    public Optional<Adjustment> evaluate(PricingView view) {
        List<LineView> involved = new ArrayList<>();
        long bundles = Long.MAX_VALUE;
        Money normalPrice = Money.zero(view.currency());
        for (Map.Entry<String, Integer> c : components.entrySet()) {
            LineView line = view.lines().stream()
                    .filter(l -> l.sku().equals(c.getKey())).findFirst().orElse(null);
            if (line == null) {
                return Optional.empty();
            }
            bundles = Math.min(bundles, line.quantity() / c.getValue());
            normalPrice = normalPrice.plus(line.unitPrice().times(c.getValue()));
            involved.add(line);
        }
        if (bundles < 1) {
            return Optional.empty();
        }
        Money savingPerBundle = normalPrice.minus(bundlePrice);
        if (savingPerBundle.minor() <= 0) {
            return Optional.empty();
        }
        final long count = bundles;
        return Adjustment.spread(meta.id(), savingPerBundle.times(count), involved,
                l -> l.unitPrice().minor() * components.get(l.sku()) * count);
    }
}
