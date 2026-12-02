package com.storefront.pricing;

import com.storefront.pricing.engine.FlatRateTax;
import com.storefront.pricing.engine.PricingEngine;
import com.storefront.pricing.engine.QuoteListener;
import com.storefront.pricing.model.Cart;
import com.storefront.pricing.model.CartItem;
import com.storefront.pricing.model.Catalog;
import com.storefront.pricing.model.Product;
import com.storefront.pricing.model.Segment;
import com.storefront.pricing.money.Money;
import com.storefront.pricing.promo.Promotion;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

final class Fixtures {
    static final Instant NOW = Instant.parse("2026-12-02T00:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private Fixtures() {}

    static Money sgd(String amount) {
        return Money.parse(amount, "SGD");
    }

    static Catalog catalog() {
        return new Catalog("SGD", List.of(
                new Product("PHONE", "Phone", "phones", sgd("1299.00")),
                new Product("CASE", "Case", "accessories", sgd("49.00")),
                new Product("CHARGER", "Charger", "accessories", sgd("39.00")),
                new Product("BUDS", "Buds", "audio", sgd("249.00")),
                new Product("CABLE", "Cable", "accessories", sgd("19.90"))));
    }

    static PricingEngine engine(List<Promotion> promotions, int taxBp, QuoteListener... listeners) {
        return new PricingEngine(catalog(), promotions, new FlatRateTax(taxBp), CLOCK, List.of(listeners));
    }

    static Cart cart(Segment segment, Set<String> coupons, Object... skuQty) {
        java.util.List<CartItem> items = new java.util.ArrayList<>();
        for (int i = 0; i < skuQty.length; i += 2) {
            items.add(new CartItem((String) skuQty[i], (Integer) skuQty[i + 1]));
        }
        return new Cart(items, segment, coupons);
    }

    static Cart cart(Object... skuQty) {
        return cart(Segment.STANDARD, Set.of(), skuQty);
    }
}
