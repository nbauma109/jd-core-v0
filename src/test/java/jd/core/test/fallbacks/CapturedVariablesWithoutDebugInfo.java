package jd.core.test.fallbacks;

import java.util.function.Supplier;
import java.util.function.Function;
/** Lambdas capturing variables, compiled without debug information. */
@SuppressWarnings({ "java:S1488", "java:S1612" }) // These shapes are the point
public class CapturedVariablesWithoutDebugInfo {
    static String local(int a) {
        String x = "x" + a;
        Supplier<String> s = () -> x + "!";
        return s.get();
    }
    static String flag(boolean b) {
        boolean chosen = b;
        char c = 'c';
        Supplier<String> s = () -> "" + chosen + c;
        return s.get();
    }
    static String param(int a, String p) {
        Function<String, String> f = q -> p + a + q;
        return f.apply("z");
    }
    static String two(long l, int a) {
        long m = l + 1;
        double d = a / 2.0;
        Supplier<String> s = () -> "" + m + d + a;
        return s.get();
    }
    static String get(Supplier<String> s) {
        return s.get();
    }
    static String nested(int a) {
        int k = a + 1;
        Supplier<String> s = () -> {
            long length = get(() -> "" + k).length();
            return "" + length + a;
        };
        return s.get();
    }
    String field = "f";
    String instance(int a) {
        int k = a * 2;
        Supplier<String> s = () -> field + k;
        return s.get();
    }
    static String second(String first, String last) {
        Function<String, String> f = q -> q + last;
        return f.apply(first);
    }
    static String swapped(String p, int a) {
        String first = p + 1;
        Function<String, String> f = q -> q + first + p;
        return f.apply("y") + a;
    }
}
