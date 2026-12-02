package com.storefront.pricing.api;

import com.storefront.pricing.engine.PricingEngine;
import com.storefront.pricing.errors.PricingException;
import com.storefront.pricing.json.Json;
import com.storefront.pricing.promo.Promotion;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * A small HTTP API built on the JDK's own server.
 *   POST /v1/quote       price a cart
 *   GET  /v1/promotions  list configured promotions
 *   GET  /health         liveness check
 * Every error uses the same shape: {"error":{"code":"...","message":"..."}}.
 */
public final class PricingServer {
    static final int MAX_BODY_BYTES = 64 * 1024;

    private final PricingEngine engine;
    private final HttpServer server;

    public PricingServer(PricingEngine engine, int port) throws IOException {
        this.engine = engine;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/v1/quote", this::quote);
        server.createContext("/v1/promotions", this::promotions);
        server.createContext("/health", ex -> respond(ex, 200, Map.of("status", "ok")));
        server.setExecutor(Executors.newFixedThreadPool(8));
    }

    public void start() {
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public void stop() {
        server.stop(0);
        ((java.util.concurrent.ExecutorService) server.getExecutor()).shutdownNow();
    }

    private void quote(HttpExchange ex) throws IOException {
        try {
            if (!"POST".equals(ex.getRequestMethod())) {
                respond(ex, 405, error("method_not_allowed", "use POST"));
                return;
            }
            byte[] body = ex.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
            if (body.length > MAX_BODY_BYTES) {
                throw new PricingException("payload_too_large", "request body exceeds " + MAX_BODY_BYTES + " bytes");
            }
            Object json = Json.parse(new String(body, StandardCharsets.UTF_8));
            respond(ex, 200, QuoteJson.toMap(engine.quote(CartParser.parse(json))));
        } catch (PricingException e) {
            respond(ex, statusFor(e.code()), error(e.code(), e.getMessage()));
        } catch (RuntimeException e) {
            respond(ex, 500, error("internal_error", "unexpected error"));
        }
    }

    private void promotions(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) {
            respond(ex, 405, error("method_not_allowed", "use GET"));
            return;
        }
        List<Object> list = new ArrayList<>();
        for (Promotion p : engine.promotions()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.id());
            m.put("description", p.meta().description());
            m.put("priority", p.meta().priority());
            m.put("group", p.meta().exclusivityGroup());
            m.put("type", p.getClass().getSimpleName());
            list.add(m);
        }
        respond(ex, 200, Map.of("promotions", list));
    }

    static int statusFor(String code) {
        return switch (code) {
            case "unknown_sku", "too_complex" -> 422;
            case "payload_too_large" -> 413;
            default -> 400;
        };
    }

    private static Map<String, Object> error(String code, String message) {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("code", code);
        inner.put("message", message);
        return Map.of("error", inner);
    }

    private static void respond(HttpExchange ex, int status, Object body) throws IOException {
        byte[] bytes = Json.write(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
