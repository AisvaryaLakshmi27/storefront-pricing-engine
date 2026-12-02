package com.storefront.pricing.errors;

public class ConfigException extends PricingException {
    private static final long serialVersionUID = 1L;

    public ConfigException(String message) {
        super("config_error", message);
    }
}
