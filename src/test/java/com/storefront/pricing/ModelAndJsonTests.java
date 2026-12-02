package com.storefront.pricing;

import static com.storefront.pricing.MiniTest.assertEquals;
import static com.storefront.pricing.MiniTest.assertThrows;

import com.storefront.pricing.errors.InvalidCartException;
import com.storefront.pricing.errors.MalformedJsonException;
import com.storefront.pricing.json.Json;
import com.storefront.pricing.model.Cart;
import com.storefront.pricing.model.CartItem;
import com.storefront.pricing.model.Segment;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ModelAndJsonTests {
    private ModelAndJsonTests() {}

    static void register(MiniTest t) {
        t.test("cart: duplicate skus merge and lines are sorted", () -> {
            Cart c = new Cart(List.of(new CartItem("B", 1), new CartItem("A", 2), new CartItem("B", 3)),
                    Segment.STANDARD, Set.of());
            assertEquals(List.of(new CartItem("A", 2), new CartItem("B", 4)), c.items());
        });
        t.test("cart: different order, same cart", () -> {
            Cart a = new Cart(List.of(new CartItem("A", 1), new CartItem("B", 1)), null, null);
            Cart b = new Cart(List.of(new CartItem("B", 1), new CartItem("A", 1)), null, null);
            assertEquals(a, b);
        });
        t.test("cart: quantity limits are enforced", () -> {
            assertThrows(InvalidCartException.class, () -> new CartItem("A", 0));
            assertThrows(InvalidCartException.class, () ->
                    new Cart(List.of(new CartItem("A", 600), new CartItem("A", 600)), null, null));
        });
        t.test("cart: coupons are trimmed and upper-cased", () -> {
            Cart c = new Cart(List.of(), null, Set.of(" flash "));
            assertEquals(Set.of("FLASH"), c.coupons());
        });
        t.test("json: parses nested values and numbers", () -> {
            Object v = Json.parse("{\"a\":[1,2.5,true,null,\"x\"],\"b\":{\"c\":-3}}");
            assertEquals("{\"a\":[1,2.5,true,null,\"x\"],\"b\":{\"c\":-3}}", Json.write(v));
        });
        t.test("json: escapes survive a round trip", () -> {
            String text = "line\n\"quoted\" \\ tab\t \u00e9";
            Object back = Json.parse(Json.write(Map.of("k", text)));
            assertEquals(text, ((Map<?, ?>) back).get("k"));
        });
        t.test("json: malformed input is rejected", () -> {
            for (String bad : new String[] {"", "{", "[1,]", "{\"a\":1,}", "{\"a\" 1}", "01", "\"abc", "{\"a\":1} x",
                    "{\"a\":1,\"a\":2}", "nul", "[1 2]"}) {
                assertThrows(MalformedJsonException.class, () -> Json.parse(bad));
            }
        });
        t.test("json: deep nesting is rejected instead of overflowing the stack", () -> {
            String deep = "[".repeat(5000) + "]".repeat(5000);
            assertThrows(MalformedJsonException.class, () -> Json.parse(deep));
        });
    }
}
