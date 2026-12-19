package jd.core.test;

/** The arguments of the calls of a generic function are not cast to the type variables of the function which is called (the shape of commons-io IOFunction) */
public interface ComposedFunctions<T, R> {

    R apply(T t);

    default <V> ComposedFunctions<T, V> andThen(ComposedFunctions<? super R, ? extends V> after) {
        return t -> after.apply(apply(t));
    }

    default <V> ComposedFunctions<V, R> compose(ComposedFunctions<? super V, ? extends T> before) {
        return v -> apply(before.apply(v));
    }
}
