package jd.core.test;

import java.io.IOException;
import java.util.concurrent.locks.ReentrantLock;

@SuppressWarnings("all") public class GuardedTryAtEndOfMethod {

    final ReentrantLock lock = new ReentrantLock();
    public int closed;
    public boolean reading;
    public boolean wasClosed;

    private void close() throws IOException {
        closed++;
    }

    /** The 'try' which ends the method is guarded by an 'if': the handler ignores the exception. */
    void closeIfNecessary() {
        boolean needToClose = false;
        lock.lock();
        try {
            reading = false;
            if (wasClosed) {
                needToClose = true;
            }
        } finally {
            lock.unlock();
        }
        if (needToClose) {
            try {
                close();
            } catch (final IOException ignored) {
                // ignored
            }
        }
    }
}
