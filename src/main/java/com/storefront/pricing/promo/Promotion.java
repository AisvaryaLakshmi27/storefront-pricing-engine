package com.storefront.pricing.promo;

import java.util.Optional;

/**
 * A pricing rule (Strategy pattern). Implementations are pure: they look at the current prices and
 * say how much they would take off, but never change anything themselves. The engine applies the result.
 * The interface is sealed so the set of rule kinds is closed and a switch over them can be checked by the compiler.
 */
public sealed interface Promotion
        permits CategoryPercentOff, BuyXGetYFree, BundleDeal, SpendThresholdOff {

    PromotionMeta meta();

    Optional<Adjustment> evaluate(PricingView view);

    default String id() {
        return meta().id();
    }
}
