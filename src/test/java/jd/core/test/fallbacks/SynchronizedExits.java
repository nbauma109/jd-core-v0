package jd.core.test.fallbacks;

import java.util.List;

/**
 * The ways of leaving a 'synchronized' block: ECJ keeps the exception of its handler on the stack, and protects the
 * handler of a block ending with a 'throw' with the range of its body.
 */
@SuppressWarnings({"java:S2696", "java:S1301", "java:S131", "java:S128", "java:S135", "java:S2445", "java:S1118", "java:S108"}) // the fixture
public class SynchronizedExits {
    static int count;
    final Object lock = new Object();

    int syncReturn(int k) {
        synchronized (lock) {
            return k + count;
        }
    }
    int syncIf(int k) {
        synchronized (lock) {
            if (k > 0) {
                return k;
            }
            count++;
        }
        return -1;
    }
    void syncLoop(List<String> l) {
        for (String s : l) {
            synchronized (lock) {
                if (s == null) continue;
                if (s.isEmpty()) break;
                count++;
            }
        }
    }
    void syncThrow(int k) {
        synchronized (lock) {
            throw new IllegalStateException("" + k);
        }
    }
    int syncNested(int k) {
        synchronized (this) {
            synchronized (lock) {
                return k;
            }
        }
    }
    int syncSwitch(int k) {
        synchronized (lock) {
            switch (k) {
                case 0: return 1;
                case 1: count++; break;
                default: count--;
            }
        }
        return 0;
    }
    int syncTry(int k) {
        synchronized (lock) {
            try {
                return 10 / k;
            } finally {
                count++;
            }
        }
    }

    int emptyBlock(int k) {
        synchronized (lock) {
        }
        return k + count;
    }

    void emptyBlockFollowed(int k) {
        synchronized (lock) {
        }
        count += k;
    }

    int finallyOutside(int k) {
        try {
            if (k > 0) {
                return k;
            }
            count += k;
        } finally {
            count++;
        }
        return -1;
    }
}
