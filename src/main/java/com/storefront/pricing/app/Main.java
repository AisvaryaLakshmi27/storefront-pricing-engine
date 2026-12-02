package com.storefront.pricing.app;

import com.storefront.pricing.api.CartParser;
import com.storefront.pricing.api.PricingServer;
import com.storefront.pricing.api.QuoteJson;
import com.storefront.pricing.config.CatalogLoader;
import com.storefront.pricing.config.PromotionFactory;
import com.storefront.pricing.engine.FlatRateTax;
import com.storefront.pricing.engine.PricingEngine;
import com.storefront.pricing.errors.PricingException;
import com.storefront.pricing.json.Json;
import com.storefront.pricing.model.Catalog;
import com.storefront.pricing.model.Quote;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Command line entry point: "serve" starts the HTTP API, "quote" prices a cart file. */
public final class Main {
    private Main() {}

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            usage();
            return;
        }
        Map<String, String> opts = new HashMap<>();
        for (int i = 1; i < args.length; i++) {
            if (args[i].startsWith("--") && i + 1 < args.length) {
                opts.put(args[i].substring(2), args[++i]);
            } else if (args[i].startsWith("--")) {
                opts.put(args[i].substring(2), "true");
            }
        }
        try {
            PricingEngine engine = buildEngine(opts);
            switch (args[0]) {
                case "serve" -> {
                    int port = Integer.parseInt(opts.getOrDefault("port", "8080"));
                    PricingServer server = new PricingServer(engine, port);
                    server.start();
                    System.out.println("Pricing API listening on http://localhost:" + server.port());
                    System.out.println("Try: curl -X POST localhost:" + server.port()
                            + "/v1/quote -d @examples/cart.json");
                }
                case "quote" -> {
                    String cartFile = opts.getOrDefault("cart", "examples/cart.json");
                    Quote quote = engine.quote(CartParser.parse(Json.parse(Files.readString(Path.of(cartFile)))));
                    System.out.println(opts.containsKey("json")
                            ? Json.write(QuoteJson.toMap(quote))
                            : ReceiptPrinter.render(quote));
                }
                default -> usage();
            }
        } catch (PricingException e) {
            System.err.println("error [" + e.code() + "]: " + e.getMessage());
            System.exit(1);
        }
    }

    private static PricingEngine buildEngine(Map<String, String> opts) throws Exception {
        Catalog catalog = CatalogLoader.fromJson(
                Files.readString(Path.of(opts.getOrDefault("catalog", "examples/catalog.json"))));
        var promotions = PromotionFactory.fromJson(
                Files.readString(Path.of(opts.getOrDefault("promotions", "examples/promotions.json"))),
                catalog.currency());
        int taxBp = Integer.parseInt(opts.getOrDefault("tax-bp", "900"));
        return new PricingEngine(catalog, promotions, new FlatRateTax(taxBp), Clock.systemUTC(), List.of());
    }

    private static void usage() {
        System.out.println("""
                Usage:
                  serve [--port 8080] [--catalog FILE] [--promotions FILE] [--tax-bp 900]
                  quote [--cart FILE] [--json] [--catalog FILE] [--promotions FILE] [--tax-bp 900]
                """);
    }
}
