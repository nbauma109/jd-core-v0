package jd.core.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Casts which the compiler does not keep (a cast to a parameterization has the erasure of its operand): the source needs them */
@SuppressWarnings({ "unchecked", "rawtypes" })
public class UncheckedGenericCasts<T, R> {

    interface Function<A, B> {
        B apply(A a);
    }

    interface Predicate<A> {
        boolean test(A a);
    }

    static final Predicate<Object> FALSE = a -> false;

    static final Predicate<?> ANY = a -> true;

    private static final Comparable<?>[] EMPTY = {};

    private final List<? extends Throwable> causes = new ArrayList<>();

    private Function<T, R> function;

    static <T> Predicate<T> alwaysFalse() {
        return (Predicate<T>) FALSE;
    }

    static <T> Predicate<T> any() {
        return (Predicate<T>) ANY;
    }

    <E extends Throwable> List<E> getCauses() {
        return (List<E>) new ArrayList<>(causes);
    }

    Comparable<String>[] emptyArray() {
        return (Comparable<String>[]) EMPTY;
    }

    <V> Function<T, V> andThen(Function<? super R, ? extends V> after) {
        Objects.requireNonNull(after, "after");
        return t -> after.apply(function.apply(t));
    }
}
