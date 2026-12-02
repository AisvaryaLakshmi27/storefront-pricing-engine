# Storefront Pricing Engine

[![CI](https://github.com/YOUR-USERNAME/storefront-pricing-engine/actions/workflows/ci.yml/badge.svg)](https://github.com/YOUR-USERNAME/storefront-pricing-engine/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-blue)
![Dependencies](https://img.shields.io/badge/dependencies-none-brightgreen)

A pricing and promotions engine for an online store, written in plain Java 21 with **no third-party libraries**.
Give it a cart and it returns the best legal price **and an explanation of why**: which promotions were
applied, which were not, and the reason for each.

> Independent portfolio project. Product names are made up. It is not affiliated with any company.

## Why this problem is interesting

Stacking discounts looks easy until you try it:

* "10% off, then 100 off" and "100 off, then 10% off" give different prices, so **order matters**.
* Some promotions cannot be combined, so the engine must **choose the best combination**, and the best
  choice depends on how the others stack.
* Splitting a discount across items must not **lose or invent a cent**.
* Customers and support teams ask "why is my price this?", so every price must be **explainable**.

## Example

```
$ make demo
Quote 180f2f12cf19ca6b (SGD)
----------------------------------------------------------
Echo Buds Pro                  1 x    249.00       249.00
   discount                                      -49.80
Braided Cable 1m               3 x     19.90        59.70
   discount                                      -19.90
Shield Case                    1 x     49.00        49.00
   discount                                       -1.34
Volt Charger 20W               1 x     39.00        39.00
   discount                                       -1.07
Aurora Phone 128GB             1 x   1299.00      1299.00
   discount                                     -225.10
----------------------------------------------------------
Subtotal                                           1695.70
Discounts                                          -297.21
Tax                                                 125.86
TOTAL                                              1524.35

Applied promotions:
  + STARTER-BUNDLE         -38.00  (Phone + case + charger bundle for 1349.00)
  + PHONE-FLASH-15         -189.51  (Flash sale: 15% off phones with code FLASH)
  + ACC-B2G1               -19.90  (Cables: buy 2, get 1 free)
  + AUDIO-HOLIDAY          -49.80  (Holiday: 20% off audio)

Not applied:
  - EDU-10                 lost exclusive group 'headline' to 'PHONE-FLASH-15'
  - SPEND-1500             conditions not met

```

The education discount lost to the flash-sale coupon, because the search found the flash sale saves more.
The S$100 spend discount did not apply because, after the other discounts, the cart fell below S$1500.
(The holiday audio promotion has a time window, so its result depends on the date you run this.)

## What is inside

| Area | What it does |
|---|---|
| `money` | `Money` stored in cents (no floating point), overflow-checked, banker's rounding, and **largest-remainder allocation** that splits an amount with exact totals |
| `promo` | Four rule types as a **sealed interface** (`Promotion`): category % off, buy X get Y free, bundles, spend-threshold. Rules are pure: they say what they would take off, and never change anything |
| `engine` | `PricingEngine`: eligibility (coupon, customer segment, time window), then a **depth-first search** over exclusive promotion groups to find the cheapest cart. Deterministic tie-breaking |
| `config` | **Factory** that builds promotions from JSON |
| `engine` events | **Observer**: listeners receive `PromotionApplied`, `PromotionRejected`, `QuoteCompleted`. A failing listener can never change a price |
| `api` | HTTP API on the JDK's built-in server, with one error format and request size limits |
| `json` | A small strict JSON parser and writer, with a nesting limit |

## Run it

You need **JDK 21** and `make`.

```bash
make test      # 41 unit and API tests
make fuzz      # 20,000 random carts checked against invariants
make demo      # print a receipt for examples/cart.json
make serve     # start the API on http://localhost:8080
```

No `make`? Compile by hand:

```bash
mkdir -p out/main
javac -d out/main $(find src/main/java -name '*.java')
java -cp out/main com.storefront.pricing.app.Main quote --cart examples/cart.json
```

### API

```bash
curl -X POST localhost:8080/v1/quote -d @examples/cart.json
curl localhost:8080/v1/promotions
curl localhost:8080/health
```

| Status | Meaning |
|---|---|
| 200 | Quote returned |
| 400 | Malformed JSON or invalid cart (`malformed_json`, `invalid_request`) |
| 405 | Wrong HTTP method |
| 413 | Body larger than 64 KB |
| 422 | Valid JSON but unprocessable (`unknown_sku`, `too_complex`) |

Every error looks like `{"error":{"code":"unknown_sku","message":"unknown sku: X"}}`.

## How it is tested

* **Unit tests** for money, cart normalisation, JSON, every promotion type, eligibility, the clock, events, config
  loading, and the HTTP API over a real socket.
* **Randomized invariant checks** (`FuzzCheck`, replayable by seed). For every random cart and promotion set:
  the total is never negative, no line goes below zero, line discounts add up to the discount total,
  the same input gives the same quote, the order of items does not change the quote, searching all combinations
  is never worse than a restricted choice, and splitting money never loses a cent.

## Design decisions and limits

Read [`docs/DECISIONS.md`](docs/DECISIONS.md) for the reasoning behind each choice and
[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the flow of a request.

Known limits (on purpose, to keep the scope clear):

* No database, authentication, or inventory. Quotes are calculated, not stored or signed.
* One currency per catalog, with 2 decimal places.
* The search over exclusive groups is exhaustive and capped at 50,000 combinations; beyond that it refuses
  the request instead of guessing.
* Two bundle promotions that use the same product can both apply to the same units. Put overlapping bundles
  in one exclusivity group to prevent this.
* `quoteId` is a fingerprint for comparing quotes. It is not a security signature.
