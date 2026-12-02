package com.storefront.pricing.config;

import com.storefront.pricing.errors.ConfigException;
import java.util.List;
import java.util.Map;

/** Small helpers for reading typed values out of parsed JSON with clear error messages. */
final class Fields {
    private Fields() {}

    @SuppressWarnings("unchecked")
    static Map<String, Object> asMap(Object o, String what) {
        if (!(o instanceof Map)) {
            throw new ConfigException(what + " must be a JSON object");
        }
        return (Map<String, Object>) o;
    }

    @SuppressWarnings("unchecked")
    static List<Object> asList(Object o, String what) {
        if (!(o instanceof List)) {
            throw new ConfigException(what + " must be a JSON array");
        }
        return (List<Object>) o;
    }

    static String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (!(v instanceof String s) || s.isBlank()) {
            throw new ConfigException("'" + key + "' must be a non-empty string");
        }
        return s;
    }

    static String optStr(Map<String, Object> m, String key) {
        return m.get(key) == null ? null : str(m, key);
    }

    static int integer(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (!(v instanceof Long l) || l < Integer.MIN_VALUE || l > Integer.MAX_VALUE) {
            throw new ConfigException("'" + key + "' must be an integer");
        }
        return l.intValue();
    }

    static int optInt(Map<String, Object> m, String key, int fallback) {
        return m.get(key) == null ? fallback : integer(m, key);
    }
}
