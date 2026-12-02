package com.storefront.pricing.engine;

@FunctionalInterface
public interface QuoteListener {
    void on(PricingEvent event);
}
