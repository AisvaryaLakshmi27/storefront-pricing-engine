package com.storefront.pricing.model;

import com.storefront.pricing.errors.InvalidCartException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * A normalised shopping cart: duplicate SKUs are merged and lines are sorted by SKU, so two carts that
 * hold the same things in a different order are equal. Coupon codes are trimmed and upper-cased.
 */
public record Cart(List<CartItem> items, Segment segment, Set<String> coupons) {
    public static final int MAX_LINES = 100;
    public static final int MAX_QUANTITY = 999;
    public static final int MAX_COUPONS = 10;

    public Cart {
        Objects.requireNonNull(items, "items");
        Map<String, Integer> merged = new TreeMap<>();
        for (CartItem item : items) {
            long q = (long) merged.getOrDefault(item.sku(), 0) + item.quantity();
            if (q > MAX_QUANTITY) {
                throw new InvalidCartException("quantity for " + item.sku() + " exceeds " + MAX_QUANTITY);
            }
            merged.put(item.sku(), (int) q);
        }
        if (merged.size() > MAX_LINES) {
            throw new InvalidCartException("a cart can hold at most " + MAX_LINES + " different products");
        }
        List<CartItem> normalised = new ArrayList<>();
        merged.forEach((sku, qty) -> normalised.add(new CartItem(sku, qty)));
        items = List.copyOf(normalised);

        segment = segment == null ? Segment.STANDARD : segment;

        TreeSet<String> codes = new TreeSet<>();
        if (coupons != null) {
            for (String c : coupons) {
                if (c == null || c.isBlank()) {
                    throw new InvalidCartException("coupon codes must not be blank");
                }
                codes.add(c.trim().toUpperCase(Locale.ROOT));
            }
        }
        if (codes.size() > MAX_COUPONS) {
            throw new InvalidCartException("at most " + MAX_COUPONS + " coupon codes allowed");
        }
        coupons = Collections.unmodifiableSet(codes);
    }
}
