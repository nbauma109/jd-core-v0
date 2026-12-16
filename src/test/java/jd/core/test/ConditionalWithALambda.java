package jd.core.test;

import java.util.function.BiFunction;

@SuppressWarnings("all") public class ConditionalWithALambda {
    static class Builder {
        BiFunction<String, Boolean, String> function;
    }

    final BiFunction<String, Boolean, String> function;
    final String separator;

    ConditionalWithALambda(Builder builder, String separator) {
        this.separator = separator;
        this.function = builder.function != null ? builder.function : (name, required) -> {
            StringBuilder buffer = new StringBuilder(name);
            if (required) {
                buffer.append(this.separator).append("required");
            }
            return buffer.toString();
        };
    }

    String format(String name, boolean required) {
        return function.apply(name, required);
    }

    static ConditionalWithALambda create(BiFunction<String, Boolean, String> given) {
        Builder builder = new Builder();
        builder.function = given;
        return new ConditionalWithALambda(builder, ":");
    }
}
