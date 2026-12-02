package com.storefront.pricing.model;

import com.storefront.pricing.errors.InvalidCartException;

public record CartItem(String sku, int quantity) {
    public CartItem {
        if (sku == null || sku.isBlank()) {
            throw new InvalidCartException("sku is required");
        }
        if (quantity < 1) {
            throw new InvalidCartException("quantity must be at least 1 for " + sku);
        }
    }
}
