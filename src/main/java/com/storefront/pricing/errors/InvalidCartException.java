package com.storefront.pricing.errors;

public class InvalidCartException extends PricingException {
    private static final long serialVersionUID = 1L;

    public InvalidCartException(String message) {
        super("invalid_request", message);
    }
}
