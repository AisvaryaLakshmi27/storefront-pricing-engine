package com.storefront.pricing;

import static com.storefront.pricing.Fixtures.cart;
import static com.storefront.pricing.Fixtures.engine;
import static com.storefront.pricing.Fixtures.sgd;
import static com.storefront.pricing.MiniTest.assertEquals;
import static com.storefront.pricing.MiniTest.assertThrows;
import static com.storefront.pricing.MiniTest.assertTrue;

import com.storefront.pricing.engine.PricingEngine;
import com.storefront.pricing.errors.PricingException;
import com.storefront.pricing.errors.UnknownSkuException;
import com.storefront.pricing.model.Cart;
import com.storefront.pricing.model.Quote;
import com.storefront.pricing.model.Segment;
import com.storefront.pricing.promo.BundleDeal;
import com.storefront.pricing.promo.BuyXGetYFree;
import com.storefront.pricing.promo.CategoryPercentOff;
import com.storefront.pricing.promo.Eligibility;
import com.storefront.pricing.promo.Promotion;
import com.storefront.pricing.promo.PromotionMeta;
import com.storefront.pricing.promo.SpendThresholdOff;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PromotionTests {
    private PromotionTests() {}

    static PromotionMeta meta(String id, int priority, String group) {
        return new PromotionMeta(id, id, priority, group, Eligibility.none());
    }

    static PromotionMeta meta(String id, int priority, String group, Eligibility e) {
        return new PromotionMeta(id, id, priority, group, e);
    }

    static void register(MiniTest t) {
        t.test("no promotions: total is list price plus tax", () -> {
            Quote q = engine(List.of(), 900).quote(cart("PHONE", 1));
            assertEquals("1299.00", q.subtotal().toPlainString());
            assertEquals("116.91", q.tax().toPlainString());
            assertEquals("1415.91", q.total().toPlainString());
        });
        t.test("category percent off applies to matching lines only", () -> {
            Promotion p = new CategoryPercentOff(meta("ACC10", 10, ""), "accessories", 1000);
            Quote q = engine(List.of(p), 0).quote(cart("CASE", 1, "BUDS", 1));
            assertEquals("4.90", q.discountTotal().toPlainString());
        });
        t.test("buy 2 get 1 free: 3 cables cost 2", () -> {
            Promotion p = new BuyXGetYFree(meta("B2G1", 10, ""), "CABLE", 2, 1);
            Quote q = engine(List.of(p), 0).quote(cart("CABLE", 3));
            assertEquals("39.80", q.netTotal().toPlainString());
        });
        t.test("buy 2 get 1 free: 5 cables only earn one free", () -> {
            Promotion p = new BuyXGetYFree(meta("B2G1", 10, ""), "CABLE", 2, 1);
            Quote q = engine(List.of(p), 0).quote(cart("CABLE", 5));
            assertEquals("19.90", q.discountTotal().toPlainString());
        });
        t.test("bundle: counts complete bundles and spreads the saving", () -> {
            Promotion p = new BundleDeal(meta("BUNDLE", 10, ""),
                    Map.of("PHONE", 1, "CASE", 1), sgd("1300.00"));
            Quote q = engine(List.of(p), 0).quote(cart("PHONE", 2, "CASE", 2));
            assertEquals("96.00", q.discountTotal().toPlainString()); // (1348-1300) * 2
        });
        t.test("bundle: incomplete bundle gives nothing", () -> {
            Promotion p = new BundleDeal(meta("BUNDLE", 10, ""),
                    Map.of("PHONE", 1, "CASE", 1), sgd("1300.00"));
            Quote q = engine(List.of(p), 0).quote(cart("PHONE", 3));
            assertTrue(q.applied().isEmpty(), "no promotion should apply");
        });
        t.test("spend threshold uses the already-discounted total", () -> {
            Promotion pct = new CategoryPercentOff(meta("PHONE10", 10, ""), "phones", 1000);
            Promotion spend = new SpendThresholdOff(meta("SPEND", 20, ""), sgd("1200.00"), sgd("50.00"));
            // 1299 - 129.90 = 1169.10 which is below 1200, so SPEND must not apply
            Quote q = engine(List.of(pct, spend), 0).quote(cart("PHONE", 1));
            assertEquals(1, q.applied().size());
            assertEquals("conditions not met", q.rejected().get(0).reason());
        });
        t.test("priority decides the order, and the order changes the price", () -> {
            Promotion fixed = new SpendThresholdOff(meta("FIXED", 1, ""), sgd("100.00"), sgd("100.00"));
            Promotion pct = new CategoryPercentOff(meta("PCT", 2, ""), "phones", 1000);
            Quote a = engine(List.of(fixed, pct), 0).quote(cart("PHONE", 1));
            // fixed first: 1299 - 100 = 1199, then 10% of 1199 = 119.90, total off 219.90
            assertEquals("219.90", a.discountTotal().toPlainString());
            Promotion fixed2 = new SpendThresholdOff(meta("FIXED", 3, ""), sgd("100.00"), sgd("100.00"));
            Quote b = engine(List.of(fixed2, pct), 0).quote(cart("PHONE", 1));
            // pct first: 129.90, then 100 off -> 229.90
            assertEquals("229.90", b.discountTotal().toPlainString());
        });
        t.test("exclusive group: the better of two alternatives wins", () -> {
            Promotion ten = new CategoryPercentOff(meta("TEN", 10, "headline"), "phones", 1000);
            Promotion fifteen = new CategoryPercentOff(meta("FIFTEEN", 10, "headline"), "phones", 1500);
            Quote q = engine(List.of(ten, fifteen), 0).quote(cart("PHONE", 1));
            assertEquals("FIFTEEN", q.applied().get(0).id());
            assertEquals("lost exclusive group 'headline' to 'FIFTEEN'", q.rejected().get(0).reason());
        });
        t.test("exclusive group: an order-dependent choice is found by search", () -> {
            // Group g: A = 100 off cart (priority 1), B = 10% off phones (priority 1).
            // Group h: C = 10% off phones (priority 2) stacks after whichever was picked.
            // Picking A then C: 100 + 10% of 1199 = 219.90. Picking B then C: 129.90 + 10% of 1169.10 = 246.81.
            Promotion a = new SpendThresholdOff(meta("A", 1, "g"), sgd("1.00"), sgd("100.00"));
            Promotion b = new CategoryPercentOff(meta("B", 1, "g"), "phones", 1000);
            Promotion c = new CategoryPercentOff(meta("C", 2, "h"), "phones", 1000);
            Quote q = engine(List.of(a, b, c), 0).quote(cart("PHONE", 1));
            assertEquals("246.81", q.discountTotal().toPlainString());
        });
        t.test("a line can never go below zero", () -> {
            Promotion big = new SpendThresholdOff(meta("BIG", 1, ""), sgd("1.00"), sgd("5000.00"));
            Quote q = engine(List.of(big), 0).quote(cart("CABLE", 1));
            assertEquals("0.00", q.netTotal().toPlainString());
            assertEquals("19.90", q.discountTotal().toPlainString());
        });
        t.test("coupon promotions need the code", () -> {
            Promotion p = new CategoryPercentOff(meta("C", 1, "", new Eligibility("SAVE", null, null, null)),
                    "phones", 1000);
            PricingEngine e = engine(List.of(p), 0);
            Quote without = e.quote(cart("PHONE", 1));
            assertEquals("requires coupon SAVE", without.rejected().get(0).reason());
            Quote with = e.quote(cart(Segment.STANDARD, Set.of("save"), "PHONE", 1));
            assertEquals("129.90", with.discountTotal().toPlainString());
        });
        t.test("segment promotions only apply to that segment", () -> {
            Promotion p = new CategoryPercentOff(meta("EDU", 1, "", new Eligibility(null, Segment.EDUCATION, null, null)),
                    "phones", 1000);
            PricingEngine e = engine(List.of(p), 0);
            assertEquals("only for EDUCATION customers", e.quote(cart("PHONE", 1)).rejected().get(0).reason());
            assertEquals("129.90",
                    e.quote(cart(Segment.EDUCATION, Set.of(), "PHONE", 1)).discountTotal().toPlainString());
        });
        t.test("time windows use the injected clock", () -> {
            Promotion future = new CategoryPercentOff(meta("SOON", 1, "",
                    new Eligibility(null, null, Instant.parse("2027-01-01T00:00:00Z"), null)), "phones", 1000);
            Promotion past = new CategoryPercentOff(meta("OLD", 1, "",
                    new Eligibility(null, null, null, Instant.parse("2026-12-02T00:00:00Z"))), "phones", 1000);
            Quote q = engine(List.of(future, past), 0).quote(cart("PHONE", 1));
            assertTrue(q.applied().isEmpty(), "neither should apply");
            assertTrue(q.rejected().get(0).reason().startsWith("expired"), "OLD ends exactly now, so it is expired");
            assertTrue(q.rejected().get(1).reason().startsWith("not started"), "SOON starts later");
        });
        t.test("unknown sku is a clear error", () ->
                assertThrows(UnknownSkuException.class, () -> engine(List.of(), 0).quote(cart("NOPE", 1))));
        t.test("too many exclusive combinations is refused, not run forever", () -> {
            List<Promotion> many = new ArrayList<>();
            for (int g = 0; g < 20; g++) {
                for (int i = 0; i < 3; i++) {
                    many.add(new CategoryPercentOff(meta("P" + g + "_" + i, 1, "group" + g), "phones", 100 + i));
                }
            }
            PricingException e = assertThrows(PricingException.class,
                    () -> engine(many, 0).quote(cart("PHONE", 1)));
            assertEquals("too_complex", e.code());
        });
        t.test("duplicate promotion ids are rejected at construction", () ->
                assertThrows(IllegalArgumentException.class, () -> engine(List.of(
                        new CategoryPercentOff(meta("X", 1, ""), "phones", 100),
                        new CategoryPercentOff(meta("X", 2, ""), "audio", 100)), 0)));
        t.test("quoteId is deterministic and changes with the cart", () -> {
            PricingEngine e = engine(List.of(), 900);
            Cart a = cart("PHONE", 1, "CASE", 2);
            Cart reordered = cart("CASE", 2, "PHONE", 1);
            assertEquals(e.quote(a).quoteId(), e.quote(reordered).quoteId());
            assertTrue(!e.quote(a).quoteId().equals(e.quote(cart("PHONE", 1, "CASE", 3)).quoteId()),
                    "different carts need different ids");
        });
    }
}
