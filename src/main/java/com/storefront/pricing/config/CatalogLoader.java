package com.storefront.pricing.config;

import static com.storefront.pricing.config.Fields.asList;
import static com.storefront.pricing.config.Fields.asMap;
import static com.storefront.pricing.config.Fields.str;

import com.storefront.pricing.errors.ConfigException;
import com.storefront.pricing.json.Json;
import com.storefront.pricing.model.Catalog;
import com.storefront.pricing.model.Product;
import com.storefront.pricing.money.Money;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Reads a catalog from JSON: {"currency":"SGD","products":[{"sku":..,"name":..,"category":..,"price":"12.50"}]} */
public final class CatalogLoader {
    private CatalogLoader() {}

    public static Catalog fromJson(String json) {
        Map<String, Object> root = asMap(Json.parse(json), "catalog");
        String currency = str(root, "currency");
        List<Product> products = new ArrayList<>();
        for (Object o : asList(root.get("products"), "products")) {
            Map<String, Object> p = asMap(o, "product");
            try {
                products.add(new Product(str(p, "sku"), str(p, "name"), str(p, "category"),
                        Money.parse(str(p, "price"), currency)));
            } catch (IllegalArgumentException e) {
                throw new ConfigException("bad product " + p.get("sku") + ": " + e.getMessage());
            }
        }
        try {
            return new Catalog(currency, products);
        } catch (IllegalArgumentException e) {
            throw new ConfigException(e.getMessage());
        }
    }
}
