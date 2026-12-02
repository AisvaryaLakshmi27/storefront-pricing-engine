package com.storefront.pricing.model;

/** A promotion that did not apply, with a human-readable reason. This is what makes a price explainable. */
public record RejectedPromotion(String id, String reason) {}
