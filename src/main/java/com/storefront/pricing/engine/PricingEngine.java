package com.storefront.pricing.engine;

import com.storefront.pricing.errors.PricingException;
import com.storefront.pricing.model.AppliedPromotion;
import com.storefront.pricing.model.Cart;
import com.storefront.pricing.model.CartItem;
import com.storefront.pricing.model.Catalog;
import com.storefront.pricing.model.Product;
import com.storefront.pricing.model.Quote;
import com.storefront.pricing.model.QuoteLine;
import com.storefront.pricing.model.RejectedPromotion;
import com.storefront.pricing.money.Money;
import com.storefront.pricing.promo.Adjustment;
import com.storefront.pricing.promo.Promotion;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Prices a cart. The engine is immutable and stateless, so one instance can serve many threads.
 *
 * How it works:
 *  1. Drop promotions the buyer is not eligible for (coupon, segment, time window) and remember why.
 *  2. Promotions with an empty exclusivity group always stack. Promotions that share a group are
 *     alternatives: at most one per group may be used.
 *  3. Try every way of picking one-or-none from each group (depth-first search), price the cart for
 *     each way by applying the chosen promotions in (priority, id) order, and keep the cheapest cart.
 *  4. Ties are broken by fewer promotions, then by id, so the answer is deterministic.
 */
public final class PricingEngine {

    /** Safety limit on the search: the product of (group size + 1) over all groups. */
    public static final long MAX_COMBINATIONS = 50_000;

    private static final Comparator<Promotion> APPLY_ORDER =
            Comparator.<Promotion>comparingInt(p -> p.meta().priority()).thenComparing(Promotion::id);

    private final Catalog catalog;
    private final List<Promotion> promotions;
    private final TaxPolicy tax;
    private final Clock clock;
    private final List<QuoteListener> listeners;

    public PricingEngine(Catalog catalog, List<Promotion> promotions, TaxPolicy tax, Clock clock,
                         List<QuoteListener> listeners) {
        Set<String> ids = new HashSet<>();
        for (Promotion p : promotions) {
            if (!ids.add(p.id())) {
                throw new IllegalArgumentException("duplicate promotion id " + p.id());
            }
        }
        this.catalog = catalog;
        this.promotions = List.copyOf(promotions);
        this.tax = tax;
        this.clock = clock;
        this.listeners = List.copyOf(listeners);
    }

    public List<Promotion> promotions() {
        return promotions;
    }

    public Catalog catalog() {
        return catalog;
    }

    public Quote quote(Cart cart) {
        String currency = catalog.currency();
        List<PricingState.Base> base = new ArrayList<>();
        for (CartItem item : cart.items()) {
            Product p = catalog.get(item.sku());
            base.add(new PricingState.Base(p.sku(), p.name(), p.category(), item.quantity(),
                    p.listPrice(), p.listPrice().times(item.quantity())));
        }

        // 1. eligibility
        Instant now = clock.instant();
        List<Promotion> eligible = new ArrayList<>();
        Map<String, String> rejectedReasons = new TreeMap<>();
        for (Promotion p : promotions) {
            String reason = p.meta().eligibility().rejectionReason(cart.segment(), cart.coupons(), now);
            if (reason == null) {
                eligible.add(p);
            } else {
                rejectedReasons.put(p.id(), reason);
            }
        }

        // 2. split into always-on promotions and exclusivity groups
        List<Promotion> always = new ArrayList<>();
        Map<String, List<Promotion>> groupMap = new TreeMap<>();
        for (Promotion p : eligible) {
            String g = p.meta().exclusivityGroup();
            if (g.isEmpty()) {
                always.add(p);
            } else {
                groupMap.computeIfAbsent(g, k -> new ArrayList<>()).add(p);
            }
        }
        List<List<Promotion>> groups = new ArrayList<>(groupMap.values());
        long combinations = 1;
        for (List<Promotion> g : groups) {
            g.sort(Comparator.comparing(Promotion::id));
            combinations *= g.size() + 1L;
            if (combinations > MAX_COMBINATIONS) {
                throw new PricingException("too_complex",
                        "too many exclusive promotion combinations to search (limit " + MAX_COMBINATIONS + ")");
            }
        }

        // 3. search
        Solver solver = new Solver(currency, base, always, groups);
        solver.search(0, new ArrayList<>());
        Evaluation best = solver.best;

        // explain everything that was not used
        Set<String> appliedIds = new HashSet<>();
        for (AppliedPromotion a : best.applied()) {
            appliedIds.add(a.id());
        }
        Set<String> selectedIds = new HashSet<>();
        for (Promotion p : best.selected()) {
            selectedIds.add(p.id());
        }
        for (Map.Entry<String, List<Promotion>> g : groupMap.entrySet()) {
            Promotion winner = g.getValue().stream().filter(p -> selectedIds.contains(p.id())).findFirst().orElse(null);
            for (Promotion p : g.getValue()) {
                if (p == winner) {
                    continue;
                }
                rejectedReasons.put(p.id(), winner != null
                        ? "lost exclusive group '" + g.getKey() + "' to '" + winner.id() + "'"
                        : "no saving in exclusive group '" + g.getKey() + "'");
            }
        }
        for (Promotion p : eligible) {
            if (!appliedIds.contains(p.id()) && !rejectedReasons.containsKey(p.id())) {
                rejectedReasons.put(p.id(), "conditions not met");
            }
        }
        List<RejectedPromotion> rejected = new ArrayList<>();
        rejectedReasons.forEach((id, reason) -> rejected.add(new RejectedPromotion(id, reason)));

        // 4. build the quote
        PricingState state = best.state();
        List<QuoteLine> lines = new ArrayList<>();
        Money subtotal = Money.zero(currency);
        Money discountTotal = Money.zero(currency);
        for (int i = 0; i < state.size(); i++) {
            PricingState.Base b = state.baseAt(i);
            Money disc = state.discountAt(i);
            Money net = b.gross().minus(disc);
            lines.add(new QuoteLine(b.sku(), b.name(), b.quantity(), b.unitPrice(), b.gross(), disc, net));
            subtotal = subtotal.plus(b.gross());
            discountTotal = discountTotal.plus(disc);
        }
        Money net = subtotal.minus(discountTotal);
        Money taxAmount = tax.taxOn(net);
        Money total = net.plus(taxAmount);
        String quoteId = fingerprint(cart, lines, best.applied(), total);
        Quote quote = new Quote(quoteId, currency, List.copyOf(lines), List.copyOf(best.applied()),
                List.copyOf(rejected), subtotal, discountTotal, net, taxAmount, total);
        publish(quote);
        return quote;
    }

    // ---- search -------------------------------------------------------------------------------

    private record Evaluation(List<Promotion> selected, PricingState state, List<AppliedPromotion> applied,
                              long discount) {}

    private final class Solver {
        private final String currency;
        private final List<PricingState.Base> base;
        private final List<Promotion> always;
        private final List<List<Promotion>> groups;
        Evaluation best;

        Solver(String currency, List<PricingState.Base> base, List<Promotion> always, List<List<Promotion>> groups) {
            this.currency = currency;
            this.base = base;
            this.always = always;
            this.groups = groups;
        }

        void search(int groupIndex, List<Promotion> chosen) {
            if (groupIndex == groups.size()) {
                consider(evaluate(chosen));
                return;
            }
            search(groupIndex + 1, chosen); // use nothing from this group
            for (Promotion p : groups.get(groupIndex)) {
                chosen.add(p);
                search(groupIndex + 1, chosen);
                chosen.remove(chosen.size() - 1);
            }
        }

        private Evaluation evaluate(List<Promotion> chosen) {
            List<Promotion> all = new ArrayList<>(always);
            all.addAll(chosen);
            all.sort(APPLY_ORDER);
            PricingState state = new PricingState(currency, base);
            List<AppliedPromotion> applied = new ArrayList<>();
            long total = 0;
            for (Promotion p : all) {
                Optional<Adjustment> adj = p.evaluate(state);
                if (adj.isPresent()) {
                    Money actual = state.apply(adj.get());
                    if (actual.minor() > 0) {
                        applied.add(new AppliedPromotion(p.id(), p.meta().description(), actual));
                        total += actual.minor();
                    }
                }
            }
            return new Evaluation(List.copyOf(chosen), state, applied, total);
        }

        private void consider(Evaluation e) {
            if (best == null || isBetter(e, best)) {
                best = e;
            }
        }

        private boolean isBetter(Evaluation a, Evaluation b) {
            if (a.discount() != b.discount()) {
                return a.discount() > b.discount();
            }
            if (a.applied().size() != b.applied().size()) {
                return a.applied().size() < b.applied().size();
            }
            return idList(a).compareTo(idList(b)) < 0;
        }

        private String idList(Evaluation e) {
            StringBuilder sb = new StringBuilder();
            e.applied().forEach(a -> sb.append(a.id()).append(','));
            return sb.toString();
        }
    }

    // ---- helpers ------------------------------------------------------------------------------

    /** A short, stable hash of the inputs and results. Equal carts always give equal ids. */
    private String fingerprint(Cart cart, List<QuoteLine> lines, List<AppliedPromotion> applied, Money total) {
        StringBuilder sb = new StringBuilder(cart.segment().name()).append('|');
        for (QuoteLine l : lines) {
            sb.append(l.sku()).append('x').append(l.quantity()).append(':').append(l.discount().minor()).append(';');
        }
        for (AppliedPromotion a : applied) {
            sb.append(a.id()).append('=').append(a.amount().minor()).append(';');
        }
        sb.append(total.minor());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                hex.append(String.format("%02x", digest[i]));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Listener failures must never change or break a price, so they are swallowed. */
    private void publish(Quote q) {
        List<PricingEvent> events = new ArrayList<>();
        q.applied().forEach(a -> events.add(new PricingEvent.PromotionApplied(q.quoteId(), a.id(), a.amount())));
        q.rejected().forEach(r -> events.add(new PricingEvent.PromotionRejected(q.quoteId(), r.id(), r.reason())));
        events.add(new PricingEvent.QuoteCompleted(q.quoteId(), q.total()));
        for (QuoteListener l : listeners) {
            for (PricingEvent e : events) {
                try {
                    l.on(e);
                } catch (RuntimeException ignored) {
                    // intentionally ignored
                }
            }
        }
    }
}
