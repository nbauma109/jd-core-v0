package jd.core.test;

import java.util.function.Predicate;
import java.util.stream.Stream;

/** The type variable which a call returns is given by the super interface: the compiler adds a cast (the shape of commons-io IOStream) */
// (the lambdas are the shape which the decompiler is tested with: method references have another byte code)
@SuppressWarnings("java:S1612")
public interface InheritedTypeArgumentCast<T> extends InheritedTypeArgumentCastSource<T, Stream<T>> {

    default boolean anyMatch(Predicate<? super T> predicate) {
        return unwrap().anyMatch(t -> predicate.test(t));
    }

    default long countMatching(Predicate<? super T> predicate) {
        return unwrap().filter(t -> predicate.test(t)).count();
    }
}
