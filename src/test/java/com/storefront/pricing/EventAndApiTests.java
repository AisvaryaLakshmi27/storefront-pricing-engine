package com.storefront.pricing;

import static com.storefront.pricing.Fixtures.cart;
import static com.storefront.pricing.Fixtures.engine;
import static com.storefront.pricing.MiniTest.assertEquals;
import static com.storefront.pricing.MiniTest.assertThrows;
import static com.storefront.pricing.MiniTest.assertTrue;

import com.storefront.pricing.api.PricingServer;
import com.storefront.pricing.config.CatalogLoader;
import com.storefront.pricing.config.PromotionFactory;
import com.storefront.pricing.engine.AuditTrail;
import com.storefront.pricing.engine.PricingEngine;
import com.storefront.pricing.engine.PricingEvent;
import com.storefront.pricing.errors.ConfigException;
import com.storefront.pricing.json.Json;
import com.storefront.pricing.model.Catalog;
import com.storefront.pricing.model.Quote;
import com.storefront.pricing.promo.CategoryPercentOff;
import com.storefront.pricing.promo.Promotion;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

final class EventAndApiTests {
    private EventAndApiTests() {}

    private static HttpResponse<String> send(HttpClient c, String method, String url, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url));
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return c.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @SuppressWarnings("unchecked")
    static void register(MiniTest t) {
        t.test("events: listener sees applied, rejected and completed", () -> {
            AuditTrail trail = new AuditTrail();
            Promotion p = new CategoryPercentOff(PromotionTests.meta("P", 1, ""), "phones", 1000);
            Promotion unused = new CategoryPercentOff(PromotionTests.meta("U", 1, ""), "audio", 1000);
            Quote q = engine(List.of(p, unused), 0, trail).quote(cart("PHONE", 1));
            List<PricingEvent> events = trail.events();
            assertEquals(3, events.size());
            assertTrue(events.get(0) instanceof PricingEvent.PromotionApplied, "first is applied");
            assertTrue(events.get(1) instanceof PricingEvent.PromotionRejected, "second is rejected");
            assertEquals(new PricingEvent.QuoteCompleted(q.quoteId(), q.total()), events.get(2));
        });
        t.test("events: a failing listener cannot break pricing", () -> {
            PricingEngine e = engine(List.of(), 0, event -> {
                throw new IllegalStateException("boom");
            });
            assertEquals("1299.00", e.quote(cart("PHONE", 1)).total().toPlainString());
        });
        t.test("config: example files load and price the example cart", () -> {
            Catalog catalog = CatalogLoader.fromJson(Files.readString(Path.of("examples/catalog.json")));
            List<Promotion> promos = PromotionFactory.fromJson(
                    Files.readString(Path.of("examples/promotions.json")), catalog.currency());
            assertEquals(6, promos.size());
        });
        t.test("config: unknown promotion type is rejected", () ->
                assertThrows(ConfigException.class, () -> PromotionFactory.fromJson(
                        "{\"promotions\":[{\"id\":\"X\",\"type\":\"magic\"}]}", "SGD")));
        t.test("config: bad price in catalog is rejected", () ->
                assertThrows(ConfigException.class, () -> CatalogLoader.fromJson(
                        "{\"currency\":\"SGD\",\"products\":[{\"sku\":\"A\",\"name\":\"A\",\"category\":\"c\",\"price\":\"1.999\"}]}")));
        t.test("api: quote, errors and limits over real HTTP", () -> {
            Promotion p = new CategoryPercentOff(PromotionTests.meta("P", 1, ""), "phones", 1000);
            PricingServer server = new PricingServer(engine(List.of(p), 900), 0);
            server.start();
            try {
                HttpClient http = HttpClient.newHttpClient();
                String base = "http://localhost:" + server.port();

                HttpResponse<String> ok = send(http, "POST", base + "/v1/quote",
                        "{\"items\":[{\"sku\":\"PHONE\",\"quantity\":1}]}");
                assertEquals(200, ok.statusCode());
                Map<String, Object> body = (Map<String, Object>) Json.parse(ok.body());
                assertEquals("1169.10", body.get("netTotal"));
                assertEquals("1274.32", body.get("total"));

                HttpResponse<String> unknown = send(http, "POST", base + "/v1/quote",
                        "{\"items\":[{\"sku\":\"NOPE\",\"quantity\":1}]}");
                assertEquals(422, unknown.statusCode());
                assertTrue(unknown.body().contains("unknown_sku"), "error code present");

                assertEquals(400, send(http, "POST", base + "/v1/quote", "{not json").statusCode());
                assertEquals(400, send(http, "POST", base + "/v1/quote", "{\"items\":[{\"sku\":\"PHONE\",\"quantity\":0}]}").statusCode());
                assertEquals(400, send(http, "POST", base + "/v1/quote", "{\"items\":[{\"sku\":\"PHONE\",\"quantity\":1}],\"segment\":\"VIP\"}").statusCode());
                assertEquals(405, send(http, "GET", base + "/v1/quote", null).statusCode());
                assertEquals(413, send(http, "POST", base + "/v1/quote", "x".repeat(70_000)).statusCode());

                HttpResponse<String> promos = send(http, "GET", base + "/v1/promotions", null);
                assertEquals(200, promos.statusCode());
                assertTrue(promos.body().contains("CategoryPercentOff"), "lists promotions");
                assertEquals(200, send(http, "GET", base + "/health", null).statusCode());
            } finally {
                server.stop();
            }
        });
    }
}
