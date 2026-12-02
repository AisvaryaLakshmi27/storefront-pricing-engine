package com.storefront.pricing;

/** Runs every test. Exit code is non-zero if anything fails, so CI can use it. */
public final class AllTests {
    private AllTests() {}

    public static void main(String[] args) {
        MiniTest t = new MiniTest();
        MoneyTests.register(t);
        ModelAndJsonTests.register(t);
        PromotionTests.register(t);
        EventAndApiTests.register(t);
        System.exit(t.runAll() == 0 ? 0 : 1);
    }
}
