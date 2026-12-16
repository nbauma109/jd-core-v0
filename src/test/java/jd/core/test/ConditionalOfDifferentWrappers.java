package jd.core.test;

import java.util.function.Function;

@SuppressWarnings("all") public class ConditionalOfDifferentWrappers {
    static final Function<String, Number> NUMBER = s -> s.indexOf('.') != -1 ? (Number) Double.valueOf(s) : (Number) Long.valueOf(s);

    static Number number(String s) {
        return s.indexOf('.') != -1 ? (Number) Double.valueOf(s) : (Number) Long.valueOf(s);
    }

    /** The wrappers are the same: the operator keeps its type. */
    static Long sameWrapper(String s, boolean b) {
        return b ? Long.valueOf(s) : Long.valueOf(0L);
    }
}
