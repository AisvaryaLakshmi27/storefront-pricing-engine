package com.storefront.pricing.errors;

public class UnknownSkuException extends PricingException {
    private static final long serialVersionUID = 1L;

    public UnknownSkuException(String message) {
        super("unknown_sku", message);
    }
}
