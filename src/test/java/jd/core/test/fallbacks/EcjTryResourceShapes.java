package jd.core.test.fallbacks;

/** Resource statements which ECJ compiles apart from the ones declaring their only resource around a body. */
@SuppressWarnings({ "java:S108", "java:S1172", "java:S1643", "java:S2095" }) // These shapes are the point
public class EcjTryResourceShapes {

    static StringBuilder log = new StringBuilder();

    static class R implements AutoCloseable {
        final String name;

        R(String name) {
            this.name = name;
            log.append("+" + name);
        }

        @Override
        public void close() {
            log.append("-" + name);
        }
    }

    static void emptyBody(int k) {
        try (R r = new R("a")) {
        }
        log.append("e");
    }

    static void emptyBodyOnVariable(int k) {
        R a = new R("a");
        try (a) {
        }
        log.append("e");
    }

    static void emptyBodyLast(int k) {
        try (R r = new R("a")) {
        }
    }

    static void emptyBodyWithTwoResources(int k) {
        try (R r = new R("a"); R s = new R("b")) {
        }
        log.append("e");
    }

    static void emptyBodyWithCatch(int k) {
        try (R r = new R("a")) {
        } catch (RuntimeException e) {
            log.append("c");
        }
        log.append("e");
    }

    static void twoVariables(int k) {
        R a = new R("a");
        R b = new R("b");
        try (a; b) {
            log.append(k);
        }
        log.append("e");
    }

    static void threeVariables(int k) {
        R a = new R("a");
        R b = new R("b");
        R c = new R("c");
        try (a; b; c) {
            log.append(k);
        }
        log.append("e");
    }

    static void variableThenResource(int k) {
        R a = new R("a");
        try (a; R b = new R("b")) {
            log.append(k);
        }
        log.append("e");
    }

    static void resourceThenVariable(int k) {
        R a = new R("a");
        try (R b = new R("b"); a) {
            log.append(k);
        }
        log.append("e");
    }

    static void variablesAroundResources(int k) {
        R a = new R("a");
        R d = new R("d");
        try (a; R b = new R("b"); R c = new R("c"); d) {
            if (k > 0) return;
            log.append(k);
        }
        log.append("e");
    }
}
