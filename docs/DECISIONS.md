# Design decisions

Each entry: what was decided, why, and what it costs.

## 1. Money is a `long` of cents, never `double`
Floating point cannot store 0.10 exactly, so sums drift. Integers are exact. Overflow is caught with
`Math.addExact` and friends, so a bug fails loudly instead of wrapping around.
*Cost:* assumes 2 decimal places, so currencies such as JPY (0) or KWD (3) need a small extension.

## 2. Banker's rounding (HALF_EVEN) for percentages
Rounding .5 always up pushes totals up over many sales. Half-to-even is the standard unbiased choice.
*Cost:* some people expect "round half up"; it is one line to change in `Money.percent`.

## 3. Splitting a discount uses the largest-remainder method
Splitting 1.00 three ways gives 0.34 + 0.33 + 0.33, and the parts always add up to exactly 1.00.
Ties go to the lower index, so the result is deterministic.

## 4. Promotions are pure; the engine applies them
A rule returns an `Adjustment` ("take this much off these lines"). It cannot change state. This makes rules easy
to test alone, and lets the engine try many combinations on fresh copies of the state.

## 5. Stacking is sequential, in (priority, id) order
Each promotion sees the prices left by the earlier ones. This matches how many stores describe discounts
("10% off, then 100 off"), and the order is explicit data. The id is the final tie-breaker so results never depend
on list order.
*Cost:* the outcome depends on priorities, so tests cover order effects.

## 6. Exclusive groups are solved by exhaustive search, not greedy choice
"Pick the best single promotion in each group" is wrong when order matters: a smaller discount can unlock a
bigger one later (see the test `an order-dependent choice is found by search`). Searching every combination is
correct. It grows fast, so there is a hard cap of 50,000 combinations and a clear `too_complex` error.
*Alternative not taken:* branch and bound. It needs an upper bound on later discounts, and with sequential
stacking a simple bound is not safe, so correctness was preferred over speed.

## 7. The engine explains every rejection
Each rejected promotion has a reason ("requires coupon X", "lost exclusive group to Y", "conditions not met").
Support teams need this, and it makes bugs visible in test output.

## 8. Listener errors are swallowed
Observers are optional extras (logging, metrics). A broken one must never change or block a price.
*Cost:* failures are silent. A production version would count and log them.

## 9. The clock is injected
`PricingEngine` takes a `java.time.Clock`. Tests use a fixed clock, so time-window rules are deterministic.

## 10. No third-party libraries
The project builds with only a JDK, so anyone can clone and run it in seconds, and there is nothing to keep
patched. A small JSON parser and test runner are included for this reason.
*Cost:* a real service would use Jackson and JUnit. The structure (package boundaries, pure core) would not change.

## 11. `quoteId` is a short SHA-256 fingerprint
Equal carts always get equal ids, which makes caching and comparing quotes easy. It is **not** a signature and
cannot prove a price was issued by the server.

## 12. Randomized invariant checking
Hand-written examples only cover cases I thought of. `FuzzCheck` generates random carts and promotion sets and
verifies rules that must always hold. A failure prints the seed, so it can be replayed exactly.
