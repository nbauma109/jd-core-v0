package jd.core.test;

import java.util.function.Supplier;

@SuppressWarnings("all") public class WildcardResultReturnedAsTypeVariable {
    interface Converter<T, E extends Exception> {
        T apply(String value) throws E;
    }

    static class Option {
        Converter<?, ?> converter;

        Converter<?, ?> getConverter() {
            return converter;
        }
    }

    static <T> T get(Supplier<T> supplier) {
        return supplier.get();
    }

    /** The converter has wildcard type arguments: its result is cast to the type variable of the method. */
    static <T> T parsed(Option option, String value, Supplier<T> defaultValue) throws Exception {
        if (option == null) {
            return get(defaultValue);
        }
        try {
            if (value == null) {
                return get(defaultValue);
            }
            return (T) option.getConverter().apply(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static <T> T direct(Option option, String value) throws Exception {
        return (T) option.getConverter().apply(value);
    }
}
