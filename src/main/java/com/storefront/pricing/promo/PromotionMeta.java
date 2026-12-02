package com.storefront.pricing.promo;

/**
 * Settings shared by every promotion.
 * priority: lower numbers are applied first (so fixed deductions can run before percentages, or the reverse).
 * exclusivityGroup: promotions in the same non-empty group cannot be combined; "" means freely stackable.
 */
public record PromotionMeta(String id, String description, int priority,
                            String exclusivityGroup, Eligibility eligibility) {
    public PromotionMeta {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("promotion id is required");
        }
        description = description == null ? id : description;
        exclusivityGroup = exclusivityGroup == null ? "" : exclusivityGroup;
        eligibility = eligibility == null ? Eligibility.none() : eligibility;
    }
}
