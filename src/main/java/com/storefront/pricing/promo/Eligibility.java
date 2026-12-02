package com.storefront.pricing.promo;

import com.storefront.pricing.model.Segment;
import java.time.Instant;
import java.util.Set;

/** Who and when a promotion is for. Any field may be null, meaning "no restriction". */
public record Eligibility(String coupon, Segment segment, Instant validFrom, Instant validUntil) {

    public static Eligibility none() {
        return new Eligibility(null, null, null, null);
    }

    /** Returns null when the promotion may be used, otherwise the reason it may not. */
    public String rejectionReason(Segment buyer, Set<String> coupons, Instant now) {
        if (validFrom != null && now.isBefore(validFrom)) {
            return "not started yet (starts " + validFrom + ")";
        }
        if (validUntil != null && !now.isBefore(validUntil)) {
            return "expired (ended " + validUntil + ")";
        }
        if (segment != null && segment != buyer) {
            return "only for " + segment + " customers";
        }
        if (coupon != null && !coupons.contains(coupon)) {
            return "requires coupon " + coupon;
        }
        return null;
    }
}
