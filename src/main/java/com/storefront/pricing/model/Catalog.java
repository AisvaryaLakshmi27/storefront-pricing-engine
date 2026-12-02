package com.storefront.pricing.model;

import com.storefront.pricing.errors.UnknownSkuException;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** An immutable set of products, all priced in one currency. */
public final class Catalog {
    private final String currency;
    private final Map<String, Product> bySku = new TreeMap<>();

    public Catalog(String currency, Collection<Product> products) {
        this.currency = currency;
        for (Product p : products) {
            if (!p.listPrice().currency().equals(currency)) {
                throw new IllegalArgumentException("product " + p.sku() + " is not priced in " + currency);
            }
            if (bySku.put(p.sku(), p) != null) {
                throw new IllegalArgumentException("duplicate sku " + p.sku());
            }
        }
    }

    public String currency() {
        return currency;
    }

    public Product get(String sku) {
        Product p = bySku.get(sku);
        if (p == null) {
            throw new UnknownSkuException("unknown sku: " + sku);
        }
        return p;
    }

    public Collection<Product> all() {
        return Collections.unmodifiableCollection(bySku.values());
    }
}
