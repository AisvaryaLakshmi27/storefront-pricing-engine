package com.storefront.pricing;

import com.storefront.pricing.engine.PricingEngine;
import com.storefront.pricing.model.Cart;
import com.storefront.pricing.model.CartItem;
import com.storefront.pricing.model.Quote;
import com.storefront.pricing.model.QuoteLine;
import com.storefront.pricing.model.Segment;
import com.storefront.pricing.money.Money;
import com.storefront.pricing.promo.BundleDeal;
import com.storefront.pricing.promo.BuyXGetYFree;
import com.storefront.pricing.promo.CategoryPercentOff;
import com.storefront.pricing.promo.Eligibility;
import com.storefront.pricing.promo.Promotion;
import com.storefront.pricing.promo.PromotionMeta;
import com.storefront.pricing.promo.SpendThresholdOff;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Property-based checking without a library. Generates thousands of random carts and promotion sets
 * from a seed and checks rules that must hold for every input. A failure prints the seed and iteration
 * so it can be replayed exactly.
 *
 * Usage: FuzzCheck [iterations] [seed]
 */
public final class FuzzCheck {
    private static final String[] SKUS = {"PHONE", "CASE", "CHARGER", "BUDS", "CABLE"};
    private static final String[] CATEGORIES = {"phones", "accessories", "audio"};
    private static final String[] GROUPS = {"", "", "g1", "g2", "g3"};

    private FuzzCheck() {}

    public static void main(String[] args) {
        int iterations = args.length > 0 ? Integer.parseInt(args[0]) : 5_000;
        long seed = args.length > 1 ? Long.parseLong(args[1]) : 1L;
        Random rnd = new Random(seed);
        long start = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            try {
                runOne(rnd);
            } catch (RuntimeException | AssertionError e) {
                System.out.println("FAILED at iteration " + i + " with seed " + seed + ": " + e);
                System.exit(1);
            }
        }
        System.out.printf("fuzz ok: %d random carts, seed %d, %d ms%n", iterations, seed,
                (System.nanoTime() - start) / 1_000_000);
    }

    private static void runOne(Random rnd) {
        List<Promotion> promos = randomPromotions(rnd);
        Cart cart = randomCart(rnd);
        PricingEngine engine = Fixtures.engine(promos, rnd.nextInt(1500));
        Quote q = engine.quote(cart);

        // 1. money rules
        check(!q.total().isNegative(), "total is negative");
        check(q.discountTotal().compareTo(q.subtotal()) <= 0, "discount exceeds subtotal");
        check(q.subtotal().minus(q.discountTotal()).equals(q.netTotal()), "subtotal - discount != net");
        Money lineSum = Money.zero("SGD");
        for (QuoteLine l : q.lines()) {
            check(!l.net().isNegative(), "a line went below zero");
            check(l.gross().minus(l.discount()).equals(l.net()), "line arithmetic broken");
            lineSum = lineSum.plus(l.discount());
        }
        check(lineSum.equals(q.discountTotal()), "line discounts do not add up to the total");
        Money appliedSum = Money.zero("SGD");
        for (var a : q.applied()) {
            check(a.amount().minor() > 0, "an applied promotion took nothing off");
            appliedSum = appliedSum.plus(a.amount());
        }
        check(appliedSum.equals(q.discountTotal()), "applied promotions do not add up to the discount");

        // 2. determinism
        check(engine.quote(cart).equals(q), "same input gave a different quote");

        // 3. order independence: same items, shuffled and split into duplicate lines
        List<CartItem> shuffled = new ArrayList<>();
        for (CartItem item : cart.items()) {
            int first = 1 + rnd.nextInt(item.quantity());
            shuffled.add(new CartItem(item.sku(), first));
            if (item.quantity() - first > 0) {
                shuffled.add(new CartItem(item.sku(), item.quantity() - first));
            }
        }
        Collections.shuffle(shuffled, rnd);
        check(engine.quote(new Cart(shuffled, cart.segment(), cart.coupons())).equals(q),
                "item order changed the quote");

        // 4. optimality: restricting each exclusive group to at most one random promotion can never beat the search
        List<Promotion> restricted = new ArrayList<>();
        Map<String, Boolean> groupTaken = new java.util.HashMap<>();
        List<Promotion> shuffledPromos = new ArrayList<>(promos);
        Collections.shuffle(shuffledPromos, rnd);
        for (Promotion p : shuffledPromos) {
            String g = p.meta().exclusivityGroup();
            if (g.isEmpty() || groupTaken.putIfAbsent(g, true) == null) {
                restricted.add(p);
            }
        }
        Quote narrower = Fixtures.engine(restricted, 0).quote(cart);
        Quote full = Fixtures.engine(promos, 0).quote(cart);
        check(full.discountTotal().compareTo(narrower.discountTotal()) >= 0,
                "searching all combinations found less than a restricted choice");

        // 5. allocation never loses cents
        int n = 1 + rnd.nextInt(6);
        long[] weights = new long[n];
        long sum = 0;
        for (int k = 0; k < n; k++) {
            weights[k] = rnd.nextInt(5) == 0 ? 0 : 1 + rnd.nextInt(100_000);
            sum += weights[k];
        }
        if (sum > 0) {
            long amount = rnd.nextInt(2_000_000) - 1_000_000;
            long parts = 0;
            for (Money m : new Money(amount, "SGD").allocate(weights)) {
                parts += m.minor();
            }
            check(parts == amount, "allocation lost or invented cents");
        }
    }

    private static Cart randomCart(Random rnd) {
        List<CartItem> items = new ArrayList<>();
        int lines = rnd.nextInt(5);
        for (int i = 0; i < lines; i++) {
            items.add(new CartItem(SKUS[rnd.nextInt(SKUS.length)], 1 + rnd.nextInt(8)));
        }
        Segment seg = Segment.values()[rnd.nextInt(Segment.values().length)];
        Set<String> coupons = rnd.nextBoolean() ? Set.of("CODE") : Set.of();
        return new Cart(items, seg, coupons);
    }

    private static List<Promotion> randomPromotions(Random rnd) {
        List<Promotion> list = new ArrayList<>();
        int count = rnd.nextInt(9);
        for (int i = 0; i < count; i++) {
            Eligibility e = switch (rnd.nextInt(4)) {
                case 0 -> new Eligibility("CODE", null, null, null);
                case 1 -> new Eligibility(null, Segment.EDUCATION, null, null);
                default -> Eligibility.none();
            };
            PromotionMeta meta = new PromotionMeta("P" + i, "promo " + i, 1 + rnd.nextInt(5),
                    GROUPS[rnd.nextInt(GROUPS.length)], e);
            list.add(switch (rnd.nextInt(4)) {
                case 0 -> new CategoryPercentOff(meta, CATEGORIES[rnd.nextInt(CATEGORIES.length)],
                        1 + rnd.nextInt(10_000));
                case 1 -> new BuyXGetYFree(meta, SKUS[rnd.nextInt(SKUS.length)], 1 + rnd.nextInt(3), 1 + rnd.nextInt(2));
                case 2 -> new BundleDeal(meta, Map.of(SKUS[rnd.nextInt(2)], 1, SKUS[2 + rnd.nextInt(3)], 1 + rnd.nextInt(2)),
                        Fixtures.sgd(String.valueOf(1 + rnd.nextInt(1500))));
                default -> new SpendThresholdOff(meta, Fixtures.sgd(String.valueOf(rnd.nextInt(2000))),
                        Fixtures.sgd(String.valueOf(1 + rnd.nextInt(500))));
            });
        }
        return list;
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }
}
