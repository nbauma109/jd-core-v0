package jd.core.test.fallbacks;

/** Cases of a switch inside a 'try' statement with a 'finally' block, which return or look like the block. */
@SuppressWarnings({"java:S2696", "java:S1301", "java:S131", "java:S1118", "java:S135"}) // the shapes of the switches are the fixture
public class FinallySwitchReturns {
    static int count;

    static void ifReturn(int k) {
        try {
            if (k == 0) return;
            count += 10;
        } finally {
            count++;
        }
    }
    static void noFinally(int k) {
        switch (k) {
            case 0: return;
            case 1: count += 10; break;
            default: count += 100;
        }
        count++;
    }
    static void notFirst(int k) {
        try {
            switch (k) {
                case 0: count += 10; break;
                case 1: return;
                default: count += 100;
            }
        } finally {
            count++;
        }
    }
    static int valued(int k) {
        try {
            switch (k) {
                case 0: return 7;
                case 1: count += 10; break;
                default: count += 100;
            }
        } finally {
            count++;
        }
        return count;
    }
    static void incremented(int k) {
        try {
            switch (k) {
                case 0: return;
                case 1: count++; break;
                default: count--;
            }
        } finally {
            count++;
        }
    }

    static void lookingLikeTheFinally(int k) {
        try {
            switch (k) {
                case 0: count += 10; break;
                case 1: count++; break;
                default: count += 100;
            }
        } finally {
            count++;
        }
    }

    static void lastStatementInLoop(int k) {
        for (int i = 0; i < 4; i++) {
            try {
                if (i == k) {
                    break;
                }
                count++;
            } finally {
                count++;
            }
        }
    }
    static void lastReturn(int k) {
        try {
            switch (k) {
                case 0: count += 10; break;
                default: return;
            }
        } finally {
            count++;
        }
    }
    static void caught(int k) {
        try {
            switch (k) {
                case 0: return;
                case 1: count += 10 / (k - 1); break;
                default: count += 100;
            }
        } catch (ArithmeticException e) {
            count += 1000;
        } finally {
            count++;
        }
    }
}
