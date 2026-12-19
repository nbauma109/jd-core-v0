package jd.core.test;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collector;

@SuppressWarnings("all") public class LambdaArgumentsOfCalls {

    private static final Set<Collector.Characteristics> NO_ID = Collections.unmodifiableSet(EnumSet.noneOf(Collector.Characteristics.class));

    /** A lambda taking the value which the call on the characters of the string receives. */
    static boolean isLowerCase(String str) {
        return (str.length() == 2 || str.length() == 3) && str.chars().allMatch(ch -> Character.isLowerCase((char) ch));
    }

    static boolean variantA(String str) {
        return str.chars().allMatch(ch -> Character.isLowerCase(ch));
    }

    static boolean variantB(String str) {
        return str.chars().allMatch(ch -> Character.isLowerCase((char) ch));
    }

    static boolean variantC(String str) {
        return str.isEmpty() && str.chars().allMatch(ch -> Character.isLowerCase(ch));
    }

    static boolean variantD(String str) {
        boolean r = str.chars().allMatch(ch -> Character.isLowerCase((char) ch));
        return r;
    }

    private static final class Simple<T, A, R> {
        Simple(Supplier<A> supplier, BiConsumer<A, T> accumulator, BinaryOperator<A> combiner, Function<A, R> finisher,
                Set<Collector.Characteristics> characteristics) {
        }
    }

    /** Lambdas and method references as the arguments of a constructor, the first one a lambda with a call. */
    static Simple<Object, ?, String> joining(CharSequence delimiter, CharSequence prefix, CharSequence suffix,
            Function<Object, String> toString) {
        return new Simple<>(() -> new StringJoiner(delimiter, prefix, suffix), (a, t) -> a.add(toString.apply(t)),
                StringJoiner::merge, StringJoiner::toString, NO_ID);
    }
}
