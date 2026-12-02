package com.storefront.pricing.model;

import com.storefront.pricing.money.Money;

public record QuoteLine(String sku, String name, int quantity, Money unitPrice,
                        Money gross, Money discount, Money net) {}
