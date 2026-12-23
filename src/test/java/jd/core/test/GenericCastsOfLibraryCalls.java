package jd.core.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

@SuppressWarnings("all") public class GenericCastsOfLibraryCalls {

    interface Fn<T, R> {
        R apply(T t);
    }

    /** The result of the generic call is the type which the argument has: no cast before the call on it. */
    static <T, R> R applyNonNull(T value, Fn<? super T, ? extends R> mapper) {
        return value != null ? Objects.requireNonNull(mapper, "mapper").apply(value) : null;
    }

    /** The same, as the argument of a call. */
    static <E extends Enum<E>> void collect(Collection<E> values, EnumSet<E> condensed) {
        values.forEach(constant -> condensed.add(Objects.requireNonNull(constant, "null elements not permitted")));
    }

    /** The array of the type variable which a call returns. */
    static <E extends Enum<E>> List<E> list(Class<E> enumClass) {
        return new ArrayList<>(Arrays.asList(enumClass.getEnumConstants()));
    }

    static <E extends Enum<E>> int length(Class<E> enumClass) {
        return (enumClass.getEnumConstants().length - 1) / 64 + 1;
    }

    /** An unchecked cast in a branch of a conditional operator. */
    static <T> Class<T> componentType(Class<T[]> cls) {
        return cls == null ? null : (Class<T>) cls.getComponentType();
    }

    static <T> Class<T> classOf(T object) {
        return object == null ? null : (Class<T>) object.getClass();
    }

    static Stream<?> of(Stream<?> stream) {
        return stream;
    }

    /** An unchecked cast of the result of a chain. */
    static <E> Stream<E> instancesOf(Class<? super E> clazz, Stream<?> stream) {
        return (Stream<E>) of(stream).filter(clazz::isInstance);
    }
}
