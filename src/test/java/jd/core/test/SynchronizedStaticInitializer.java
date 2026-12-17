package jd.core.test;

public class SynchronizedStaticInitializer {

    static final Object LOCK = new Object();
    static long total;

    static {
        long value;
        synchronized (LOCK) {
            value = System.currentTimeMillis();
        }
        total = value + 1;
    }
}
