package com.storefront.pricing;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** A tiny test runner so the project needs no downloads: register named tests, run them, count failures. */
public final class MiniTest {
    @FunctionalInterface
    public interface Body {
        void run() throws Exception;
    }

    private record Case(String name, Body body) {}

    private final List<Case> cases = new ArrayList<>();

    public void test(String name, Body body) {
        cases.add(new Case(name, body));
    }

    /** Runs everything and returns the number of failures. */
    public int runAll() {
        int failed = 0;
        for (Case c : cases) {
            try {
                c.body().run();
                System.out.println("  ok    " + c.name());
            } catch (Throwable t) {
                failed++;
                System.out.println("  FAIL  " + c.name() + "\n        " + t);
            }
        }
        System.out.println("\n" + (cases.size() - failed) + " passed, " + failed + " failed");
        return failed;
    }

    public static void assertEquals(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    public static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static <T extends Throwable> T assertThrows(Class<T> type, Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) {
                return type.cast(t);
            }
            throw new AssertionError("expected " + type.getSimpleName() + " but got " + t);
        }
        throw new AssertionError("expected " + type.getSimpleName() + " but nothing was thrown");
    }
}
