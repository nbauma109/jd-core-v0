package jd.core.test;

import java.util.function.Supplier;

@SuppressWarnings("all") public class FinallyCallingALambda {
    static void log(Supplier<String> message) {
        System.out.println(message.get());
    }

    static Object create(boolean available) throws Exception {
        if (available) {
            try {
                return Class.forName("java.lang.Object").getConstructor().newInstance();
            } catch (LinkageError | ReflectiveOperationException ignored) {
                // use the next one
            } finally {
                log(() -> "[LOOKUP] Loading the first factory");
            }
        }
        try {
            return Class.forName("java.lang.String").getConstructor().newInstance();
        } catch (LinkageError | ReflectiveOperationException ignored) {
            // use the next one
        } finally {
            log(() -> "[LOOKUP] Loading the second factory");
        }
        return null;
    }

    /** The catch has no statement: the compiler gives no range of the finally block to its handler. */
    static Object emptyCatchWhichFollowsAReturn() {
        try {
            return String.valueOf(1);
        } catch (RuntimeException ignored) {
        } finally {
            log(() -> "[LOOKUP] Loading the third factory");
        }
        return null;
    }
}
