package com.storefront.pricing.promo;

import com.storefront.pricing.money.Money;

/** A read-only snapshot of one cart line while promotions are being worked out. */
public record LineView(int index, String sku, String category, int quantity,
                       Money unitPrice, Money gross, Money net) {}
