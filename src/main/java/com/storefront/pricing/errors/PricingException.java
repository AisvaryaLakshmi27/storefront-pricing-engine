package com.storefront.pricing.errors;

/** Base class for every error this library raises on purpose. Carries a stable machine-readable code. */
public class PricingException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final String code;

    public PricingException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
