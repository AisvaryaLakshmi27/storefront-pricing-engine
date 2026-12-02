package com.storefront.pricing.model;

import com.storefront.pricing.money.Money;

public record AppliedPromotion(String id, String description, Money amount) {}
