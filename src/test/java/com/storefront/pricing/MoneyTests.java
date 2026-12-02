package com.storefront.pricing;

import static com.storefront.pricing.MiniTest.assertEquals;
import static com.storefront.pricing.MiniTest.assertThrows;
import static com.storefront.pricing.MiniTest.assertTrue;

import com.storefront.pricing.money.Money;

final class MoneyTests {
    private MoneyTests() {}

    static void register(MiniTest t) {
        t.test("money: parse and print", () -> {
            assertEquals(129900L, Money.parse("1299", "SGD").minor());
            assertEquals("19.90", Money.parse("19.9", "SGD").toPlainString());
            assertEquals("-0.05", new Money(-5, "SGD").toPlainString());
        });
        t.test("money: more than 2 decimals is rejected, not rounded", () ->
                assertThrows(IllegalArgumentException.class, () -> Money.parse("1.005", "SGD")));
        t.test("money: mixing currencies fails", () ->
                assertThrows(IllegalArgumentException.class, () ->
                        Money.parse("1", "SGD").plus(Money.parse("1", "USD"))));
        t.test("money: overflow is detected", () ->
                assertThrows(ArithmeticException.class, () -> new Money(Long.MAX_VALUE, "SGD").times(2)));
        t.test("money: percent uses banker's rounding", () -> {
            assertEquals(2L, new Money(25, "SGD").percent(1000).minor());  // 2.5 -> 2
            assertEquals(4L, new Money(35, "SGD").percent(1000).minor());  // 3.5 -> 4
        });
        t.test("money: allocate never loses a cent", () -> {
            Money[] parts = new Money(100, "SGD").allocate(new long[] {1, 1, 1});
            assertEquals(100L, parts[0].minor() + parts[1].minor() + parts[2].minor());
            assertEquals(34L, parts[0].minor()); // tie goes to the lowest index
            assertEquals(33L, parts[1].minor());
        });
        t.test("money: allocate follows weights and handles zero weights", () -> {
            Money[] parts = new Money(1000, "SGD").allocate(new long[] {3, 0, 1});
            assertEquals(750L, parts[0].minor());
            assertEquals(0L, parts[1].minor());
            assertEquals(250L, parts[2].minor());
        });
        t.test("money: allocate works for negative amounts", () -> {
            Money[] parts = new Money(-100, "SGD").allocate(new long[] {1, 1, 1});
            assertEquals(-100L, parts[0].minor() + parts[1].minor() + parts[2].minor());
            assertTrue(parts[0].minor() <= 0, "parts must keep the sign");
        });
        t.test("money: allocate rejects bad weights", () -> {
            assertThrows(IllegalArgumentException.class, () -> new Money(1, "SGD").allocate(new long[] {0, 0}));
            assertThrows(IllegalArgumentException.class, () -> new Money(1, "SGD").allocate(new long[] {-1, 2}));
            assertThrows(IllegalArgumentException.class, () -> new Money(1, "SGD").allocate(new long[] {}));
        });
    }
}
