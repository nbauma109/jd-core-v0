package jd.core.test;

import java.util.Properties;
import java.util.function.Supplier;

@SuppressWarnings("all") public class LambdaCapturingTwoVariablesOfTheSameName {
    static void log(Supplier<String> message) {
        System.out.println(message.get());
    }

    static String create(String name) {
        return name;
    }

    /** Two variables of the same name, in two blocks, are each captured by a lambda: each is assigned once. */
    static String lookup(Properties properties, boolean first) {
        String result = null;
        try {
            final String factoryClass = System.getProperty("first");
            if (factoryClass != null) {
                log(() -> "[LOOKUP] Creating an instance of '" + factoryClass + "'");
                result = create(factoryClass);
            }
        } catch (SecurityException e) {
            log(() -> "[LOOKUP] Not allowed");
        }
        if (result == null) {
            if (properties != null) {
                final String factoryClass = properties.getProperty("second");
                if (factoryClass != null) {
                    log(() -> "[LOOKUP] Properties file specifies '" + factoryClass + "'");
                    result = create(factoryClass);
                }
            }
        }
        return result;
    }
}
