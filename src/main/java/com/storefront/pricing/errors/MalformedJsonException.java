package com.storefront.pricing.errors;

public class MalformedJsonException extends PricingException {
    private static final long serialVersionUID = 1L;

    public MalformedJsonException(String message) {
        super("malformed_json", message);
    }
}
