package jd.core.test;

import java.security.AccessController;
import java.security.PrivilegedAction;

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
}
