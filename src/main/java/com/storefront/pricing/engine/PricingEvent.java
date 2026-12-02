package com.storefront.pricing.engine;

import com.storefront.pricing.money.Money;

/** Things the engine announces to listeners (Observer pattern). */
public sealed interface PricingEvent {
    record PromotionApplied(String quoteId, String promotionId, Money amount) implements PricingEvent {}

    record PromotionRejected(String quoteId, String promotionId, String reason) implements PricingEvent {}

    record QuoteCompleted(String quoteId, Money total) implements PricingEvent {}
}
