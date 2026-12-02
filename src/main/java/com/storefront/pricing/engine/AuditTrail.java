package com.storefront.pricing.engine;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** A listener that remembers every event, in order. Safe to use from many threads. */
public final class AuditTrail implements QuoteListener {
    private final List<PricingEvent> events = new CopyOnWriteArrayList<>();

    @Override
    public void on(PricingEvent event) {
        events.add(event);
    }

    public List<PricingEvent> events() {
        return List.copyOf(events);
    }
}
