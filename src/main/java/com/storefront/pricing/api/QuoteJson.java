package com.storefront.pricing.api;

import com.storefront.pricing.model.Quote;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Converts a Quote into plain maps and lists, ready for the JSON writer. Money is written as decimal strings. */
public final class QuoteJson {
    private QuoteJson() {}

    public static Map<String, Object> toMap(Quote q) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("quoteId", q.quoteId());
        out.put("currency", q.currency());
        List<Object> lines = new ArrayList<>();
        q.lines().forEach(l -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("sku", l.sku());
            m.put("name", l.name());
            m.put("quantity", l.quantity());
            m.put("unitPrice", l.unitPrice().toPlainString());
            m.put("gross", l.gross().toPlainString());
            m.put("discount", l.discount().toPlainString());
            m.put("net", l.net().toPlainString());
            lines.add(m);
        });
        out.put("lines", lines);
        List<Object> applied = new ArrayList<>();
        q.applied().forEach(a -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.id());
            m.put("description", a.description());
            m.put("amount", a.amount().toPlainString());
            applied.add(m);
        });
        out.put("appliedPromotions", applied);
        List<Object> rejected = new ArrayList<>();
        q.rejected().forEach(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.id());
            m.put("reason", r.reason());
            rejected.add(m);
        });
        out.put("rejectedPromotions", rejected);
        out.put("subtotal", q.subtotal().toPlainString());
        out.put("discountTotal", q.discountTotal().toPlainString());
        out.put("netTotal", q.netTotal().toPlainString());
        out.put("tax", q.tax().toPlainString());
        out.put("total", q.total().toPlainString());
        return out;
    }
}
