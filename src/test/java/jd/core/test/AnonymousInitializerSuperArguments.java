package jd.core.test;

public class AnonymousInitializerSuperArguments {
    public Thread createWithConstant() {
        return new Thread("constant") {
            {
                setPriority(MIN_PRIORITY);
            }
        };
    }

    public Thread createWithParameter(ThreadGroup group, String name) {
        return new Thread(group, name) {
            {
                setDaemon(true);
            }
        };
    }

    public Thread createWithWideParameter(ThreadGroup group, long stackSize) {
        return new Thread(group, null, "wide", stackSize) {
            {
                setDaemon(false);
            }
        };
    }

    public enum Level {
        LOW(1) {
            {
                Thread.yield();
            }
        };

        Level(int value) {
        }
    }
}
