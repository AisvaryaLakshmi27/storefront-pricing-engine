package com.storefront.pricing.config;

import static com.storefront.pricing.config.Fields.asList;
import static com.storefront.pricing.config.Fields.asMap;
import static com.storefront.pricing.config.Fields.integer;
import static com.storefront.pricing.config.Fields.optInt;
import static com.storefront.pricing.config.Fields.optStr;
import static com.storefront.pricing.config.Fields.str;

import com.storefront.pricing.errors.ConfigException;
import com.storefront.pricing.json.Json;
import com.storefront.pricing.model.Segment;
import com.storefront.pricing.money.Money;
import com.storefront.pricing.promo.BundleDeal;
import com.storefront.pricing.promo.BuyXGetYFree;
import com.storefront.pricing.promo.CategoryPercentOff;
import com.storefront.pricing.promo.Eligibility;
import com.storefront.pricing.promo.Promotion;
import com.storefront.pricing.promo.PromotionMeta;
import com.storefront.pricing.promo.SpendThresholdOff;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Builds promotions from JSON (Factory pattern). Supported "type" values:
 * category_percent_off, buy_x_get_y_free, bundle, spend_threshold_off.
 */
public final class PromotionFactory {
    private PromotionFactory() {}

    public static List<Promotion> fromJson(String json, String currency) {
        Map<String, Object> root = asMap(Json.parse(json), "promotions file");
        List<Promotion> result = new ArrayList<>();
        for (Object o : asList(root.get("promotions"), "promotions")) {
            Map<String, Object> m = asMap(o, "promotion");
            try {
                result.add(create(m, currency));
            } catch (IllegalArgumentException e) {
                throw new ConfigException("bad promotion '" + m.get("id") + "': " + e.getMessage());
            }
        }
        return result;
    }

    public static Promotion create(Map<String, Object> m, String currency) {
        PromotionMeta meta = new PromotionMeta(
                str(m, "id"),
                optStr(m, "description"),
                optInt(m, "priority", 100),
                optStr(m, "group"),
                new Eligibility(
                        optStr(m, "coupon") == null ? null : optStr(m, "coupon").trim().toUpperCase(),
                        optStr(m, "segment") == null ? null : parseSegment(str(m, "segment")),
                        instant(m, "validFrom"),
                        instant(m, "validUntil")));
        String type = str(m, "type");
        switch (type) {
            case "category_percent_off":
                return new CategoryPercentOff(meta, str(m, "category"), basisPoints(m.get("percentOff")));
            case "buy_x_get_y_free":
                return new BuyXGetYFree(meta, str(m, "sku"), integer(m, "buy"), integer(m, "free"));
            case "bundle": {
                Map<String, Object> raw = asMap(m.get("items"), "'items'");
                Map<String, Integer> components = new TreeMap<>();
                for (Map.Entry<String, Object> e : raw.entrySet()) {
                    if (!(e.getValue() instanceof Long q) || q < 1 || q > 999) {
                        throw new ConfigException("bundle quantity for " + e.getKey() + " must be 1-999");
                    }
                    components.put(e.getKey(), q.intValue());
                }
                return new BundleDeal(meta, components, Money.parse(str(m, "bundlePrice"), currency));
            }
            case "spend_threshold_off":
                return new SpendThresholdOff(meta, Money.parse(str(m, "threshold"), currency),
                        Money.parse(str(m, "off"), currency));
            default:
                throw new ConfigException("unknown promotion type '" + type + "'");
        }
    }

    private static int basisPoints(Object percent) {
        if (!(percent instanceof Number n)) {
            throw new ConfigException("'percentOff' must be a number");
        }
        try {
            return BigDecimal.valueOf(n.doubleValue()).movePointRight(2)
                    .setScale(0, RoundingMode.HALF_EVEN).intValueExact();
        } catch (ArithmeticException e) {
            throw new ConfigException("'percentOff' is out of range");
        }
    }

    private static Segment parseSegment(String s) {
        try {
            return Segment.valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ConfigException("unknown segment '" + s + "'");
        }
    }

    private static Instant instant(Map<String, Object> m, String key) {
        String v = optStr(m, key);
        if (v == null) {
            return null;
        }
        try {
            return Instant.parse(v);
        } catch (DateTimeParseException e) {
            throw new ConfigException("'" + key + "' must be an ISO-8601 instant like 2026-12-01T00:00:00Z");
        }
    }
}
