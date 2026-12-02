package com.storefront.pricing.engine;

import com.storefront.pricing.money.Money;
import com.storefront.pricing.promo.Adjustment;
import com.storefront.pricing.promo.LineView;
import com.storefront.pricing.promo.PricingView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The mutable working copy used while one candidate set of promotions is tried.
 * Only the engine can change it; promotions only see it through {@link PricingView}.
 */
final class PricingState implements PricingView {

    record Base(String sku, String name, String category, int quantity, Money unitPrice, Money gross) {}

    private final String currency;
    private final List<Base> base;
    private final long[] discount;

    PricingState(String currency, List<Base> base) {
        this.currency = currency;
        this.base = base;
        this.discount = new long[base.size()];
    }

    @Override
    public String currency() {
        return currency;
    }

    @Override
    public List<LineView> lines() {
        List<LineView> views = new ArrayList<>(base.size());
        for (int i = 0; i < base.size(); i++) {
            Base b = base.get(i);
            views.add(new LineView(i, b.sku(), b.category(), b.quantity(), b.unitPrice(), b.gross(),
                    new Money(b.gross().minor() - discount[i], currency)));
        }
        return views;
    }

    /** Applies an adjustment, never taking a line below zero. Returns what was really taken off. */
    Money apply(Adjustment adjustment) {
        long applied = 0;
        for (Map.Entry<Integer, Money> e : adjustment.lineDiscounts().entrySet()) {
            int i = e.getKey();
            long room = base.get(i).gross().minor() - discount[i];
            long take = Math.min(e.getValue().minor(), room);
            discount[i] += take;
            applied += take;
        }
        return new Money(applied, currency);
    }

    Money discountAt(int index) {
        return new Money(discount[index], currency);
    }

    Base baseAt(int index) {
        return base.get(index);
    }

    int size() {
        return base.size();
    }
}
