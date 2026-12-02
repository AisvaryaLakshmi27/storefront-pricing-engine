package com.storefront.pricing.model;

import com.storefront.pricing.money.Money;
import java.util.List;

/** The full, explainable result of pricing a cart. */
public record Quote(String quoteId, String currency, List<QuoteLine> lines,
                    List<AppliedPromotion> applied, List<RejectedPromotion> rejected,
                    Money subtotal, Money discountTotal, Money netTotal, Money tax, Money total) {}
