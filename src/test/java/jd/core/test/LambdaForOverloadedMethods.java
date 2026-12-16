package jd.core.test;

import java.security.AccessController;
import java.security.PrivilegedAction;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.concurrent.ScheduledExecutorService;

@SuppressWarnings("all") public class LambdaForOverloadedMethods {
    static String property() {
        return AccessController.doPrivileged((PrivilegedAction<String>) () -> System.getProperty("user.home"));
    }

    static ClassLoader loader() {
        return AccessController.doPrivileged((PrivilegedAction<ClassLoader>) LambdaForOverloadedMethods::contextLoader);
    }

    static ClassLoader contextLoader() {
        return Thread.currentThread().getContextClassLoader();
    }

    /** The overloads of submit are declared by the super interface of the one which is called. */
    static Future<String> inheritedOverloads(ScheduledExecutorService executor) {
        return executor.submit(() -> "value");
    }

    static String use(Function<String, String> function) {
        return function.apply(" function ");
    }

    static String use(Supplier<String> supplier) {
        return supplier.get();
    }

    /** The functional interface takes a parameter: a raw type would not type the method reference. */
    static String withParameter() {
        return use(String::trim);
    }

    static String withoutParameter() {
        return use(() -> "supplied");
    }
}
