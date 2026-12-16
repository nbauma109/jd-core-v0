package jd.core.test;

import java.security.AccessController;
import java.security.PrivilegedAction;
import java.util.concurrent.Callable;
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

    /** The only abstract method of this interface is declared by its super interface. */
    interface StringSupplier extends Supplier<String> {
    }

    static String choose(StringSupplier supplier) {
        return supplier.get();
    }

    static String choose(Callable<String> callable) throws Exception {
        return callable.call();
    }

    static String inheritedMethod() {
        return choose((StringSupplier) () -> "value");
    }

    interface Parent {
        Object get();
    }

    /** The method of the interface is declared twice, with the return types of the interface and of its super interface. */
    interface Child extends Parent {
        @Override
        String get();
    }

    static String pick(Child child) {
        return child.get();
    }

    static String pick(Callable<String> callable) throws Exception {
        return callable.call();
    }

    static String covariantMethod() {
        return pick((Child) () -> "value");
    }
}
