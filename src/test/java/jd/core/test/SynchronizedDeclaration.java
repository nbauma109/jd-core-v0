package jd.core.test;

import java.util.concurrent.TimeUnit;

public class SynchronizedDeclaration implements Runnable {

    private boolean stopped;
    private long timeout;

    @Override
    public void run() {
        long startTimeMillis = System.currentTimeMillis();
        boolean isWaiting;
        synchronized (this) {
            long timeoutMillis = TimeUnit.MILLISECONDS.toMillis(timeout);
            long timeLeftMillis = timeoutMillis - (System.currentTimeMillis() - startTimeMillis);
            isWaiting = timeLeftMillis > 0;
            while (!stopped && isWaiting) {
                try {
                    wait(timeLeftMillis);
                } catch (InterruptedException e) {
                    // ignored
                }
                timeLeftMillis = timeoutMillis - (System.currentTimeMillis() - startTimeMillis);
                isWaiting = timeLeftMillis > 0;
            }
        }
        if (!isWaiting) {
            System.out.println("timeout");
        }
    }
}
