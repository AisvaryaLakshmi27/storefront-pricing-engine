package com.storefront.pricing.app;

import com.storefront.pricing.model.Quote;

/** Renders a quote as a plain-text receipt that shows why the price is what it is. */
public final class ReceiptPrinter {
    private ReceiptPrinter() {}

    public static String render(Quote q) {
        StringBuilder sb = new StringBuilder();
        sb.append("Quote ").append(q.quoteId()).append(" (").append(q.currency()).append(")\n");
        sb.append("-".repeat(58)).append('\n');
        q.lines().forEach(l -> {
            sb.append(String.format("%-28s %3d x %9s %12s%n", l.name(), l.quantity(),
                    l.unitPrice().toPlainString(), l.gross().toPlainString()));
            if (!l.discount().isZero()) {
                sb.append(String.format("%-28s %26s%n", "   discount", "-" + l.discount().toPlainString()));
            }
        });
        sb.append("-".repeat(58)).append('\n');
        row(sb, "Subtotal", q.subtotal().toPlainString());
        row(sb, "Discounts", "-" + q.discountTotal().toPlainString());
        row(sb, "Tax", q.tax().toPlainString());
        row(sb, "TOTAL", q.total().toPlainString());
        if (!q.applied().isEmpty()) {
            sb.append("\nApplied promotions:\n");
            q.applied().forEach(a -> sb.append(String.format("  + %-22s -%s  (%s)%n", a.id(),
                    a.amount().toPlainString(), a.description())));
        }
        if (!q.rejected().isEmpty()) {
            sb.append("\nNot applied:\n");
            q.rejected().forEach(r -> sb.append(String.format("  - %-22s %s%n", r.id(), r.reason())));
        }
        return sb.toString();
    }

    private static void row(StringBuilder sb, String label, String value) {
        sb.append(String.format("%-40s %17s%n", label, value));
    }
}
