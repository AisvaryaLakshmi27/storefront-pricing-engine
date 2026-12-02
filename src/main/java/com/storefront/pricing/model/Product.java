package com.storefront.pricing.model;

import com.storefront.pricing.money.Money;

public record Product(String sku, String name, String category, Money listPrice) {
    public Product {
        if (sku == null || sku.isBlank() || name == null || category == null) {
            throw new IllegalArgumentException("sku, name and category are required");
        }
        if (listPrice.isNegative()) {
            throw new IllegalArgumentException("list price must not be negative: " + sku);
        }
    }
}
