package jd.core.test;

public class SynchronizedDeclaration implements Runnable {

    private boolean stopped;
    private long timeout;

    @Override
    public void run() {
        long startTimeMillis = System.currentTimeMillis();
        boolean isWaiting;
        synchronized (this) {
            long timeLeftMillis = timeout - (System.currentTimeMillis() - startTimeMillis);
            isWaiting = timeLeftMillis > 0;
            do {
                try {
                    wait(timeLeftMillis);
                } catch (InterruptedException e) {
                    // ignored
                }
                timeLeftMillis = timeout - (System.currentTimeMillis() - startTimeMillis);
                isWaiting = timeLeftMillis > 0;
            } while (!stopped && isWaiting);
        }
        if (!isWaiting) {
            System.out.println("timeout");
        }
    }
}
