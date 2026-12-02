# Architecture

## Flow of one quote

```
HTTP request / CLI
      |
  CartParser  ------------ invalid input -> 400
      |
     Cart  (normalised: merged duplicates, sorted lines, upper-cased coupons)
      |
 PricingEngine.quote
   1. look up every SKU in the Catalog         (unknown -> 422)
   2. eligibility: time window, segment, coupon -> keep or reject with a reason
   3. split the eligible promotions:
        group "" ........ always applied
        group "x" ....... alternatives: use at most one
   4. Solver: depth-first search over "one-or-none from each group"
        for each choice: apply promotions in (priority, id) order on a fresh PricingState
        keep the choice with the largest discount (ties: fewer promotions, then ids)
   5. explain everything not applied
   6. add tax, compute quoteId, publish events
      |
    Quote -> QuoteJson -> HTTP response / ReceiptPrinter
```

## Packages

* `money`: value type for amounts. Knows nothing about shops.
* `model`: products, carts, quotes. Plain immutable records.
* `promo`: the rules. They depend on `PricingView` (read-only), never on the engine.
* `engine`: the algorithm, tax, events. The only place prices are changed.
* `config`, `json`, `api`, `app`: the outer layers. Nothing in the core depends on them.

Dependencies point inwards: `app -> api -> engine -> promo -> money`.

## Patterns used (and why)

* **Strategy** (`Promotion`): each rule is its own class, so adding a rule means adding one class.
* **Sealed interface**: the compiler knows every rule type.
* **Factory** (`PromotionFactory`): turns JSON into rule objects and validates inputs.
* **Observer** (`QuoteListener`): audit logs or metrics can listen without the engine knowing about them.
* **Value objects** (`Money`, `Cart`): they check their own rules when created, so invalid states cannot exist.

## Complexity

With `g` exclusive groups holding `n1..ng` promotions, the search tries `(n1+1) x ... x (ng+1)` combinations,
and each one applies at most `p` promotions to `L` lines: `O(combinations x p x L)`.
The engine refuses to run past 50,000 combinations.
