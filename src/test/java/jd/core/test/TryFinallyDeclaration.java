package jd.core.test;

import java.util.concurrent.locks.ReentrantLock;

/** A variable assigned in the try block of a try-finally and read after it is declared before the statement (the shape of commons-io ReadAheadInputStream.skip) */
public class TryFinallyDeclaration {

    private final ReentrantLock lock = new ReentrantLock();

    public long skip(long n) {
        if (n <= 0L) {
            return 0L;
        }
        final long skipped;
        lock.lock();
        try {
            skipped = work(n);
        } finally {
            lock.unlock();
        }
        return skipped;
    }

    private long work(long n) {
        return n * 2;
    }
}
