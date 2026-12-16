package jd.core.test;

import java.util.Comparator;

@SuppressWarnings("all") public class LambdaWithLoopAndTests {
    /** A lambda with a loop and tests, which is analyzed twice: the tests must not be inverted twice. */
    public static final Comparator<CharSequence> COMPARATOR = (o1, o2) -> {
        final int o1Length = o1.length();
        final int o2Length = o2.length();
        for (int i = 0; i < o1Length; i++) {
            if (i >= o2Length) {
                return +1;
            }
            final int c = o1.charAt(i) - o2.charAt(i);
            if (c != 0) {
                return c;
            }
        }
        if (o1Length < o2Length) {
            return -1;
        }
        return 0;
    };
}
