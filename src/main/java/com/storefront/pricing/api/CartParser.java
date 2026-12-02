package com.storefront.pricing.api;

import com.storefront.pricing.errors.InvalidCartException;
import com.storefront.pricing.model.Cart;
import com.storefront.pricing.model.CartItem;
import com.storefront.pricing.model.Segment;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Turns parsed JSON into a validated Cart. Anything wrong becomes an InvalidCartException (HTTP 400). */
public final class CartParser {
    private CartParser() {}

    public static Cart parse(Object json) {
        if (!(json instanceof Map<?, ?> root)) {
            throw new InvalidCartException("request body must be a JSON object");
        }
        if (!(root.get("items") instanceof List<?> rawItems)) {
            throw new InvalidCartException("'items' must be an array");
        }
        List<CartItem> items = new ArrayList<>();
        for (Object o : rawItems) {
            if (!(o instanceof Map<?, ?> m) || !(m.get("sku") instanceof String sku)
                    || !(m.get("quantity") instanceof Long qty) || qty > Cart.MAX_QUANTITY) {
                throw new InvalidCartException("each item needs a string 'sku' and an integer 'quantity' up to "
                        + Cart.MAX_QUANTITY);
            }
            items.add(new CartItem(sku, qty.intValue()));
        }
        Segment segment = Segment.STANDARD;
        Object seg = root.get("segment");
        if (seg != null) {
            if (!(seg instanceof String s)) {
                throw new InvalidCartException("'segment' must be a string");
            }
            try {
                segment = Segment.valueOf(s.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new InvalidCartException("unknown segment '" + s + "'");
            }
        }
        Set<String> coupons = new LinkedHashSet<>();
        Object rawCoupons = root.get("coupons");
        if (rawCoupons != null) {
            if (!(rawCoupons instanceof List<?> list)) {
                throw new InvalidCartException("'coupons' must be an array of strings");
            }
            for (Object c : list) {
                if (!(c instanceof String s)) {
                    throw new InvalidCartException("'coupons' must be an array of strings");
                }
                coupons.add(s);
            }
        }
        return new Cart(items, segment, coupons);
    }
}
