package jd.core.test.fallbacks;

/** Breaks leaving a labeled block from a loop whose condition ends it, as ECJ compiles all the loops. */
@SuppressWarnings({ "java:S135", "java:S1643", "java:S1199", "java:S127" }) // These shapes are the point
public class LabeledBreakOutOfLoop {

    static String log = "";

    static void inForLoop(int a, int b) {
        outer: {
            for (int i = 0; i < a; i++) {
                if (b == i) {
                    log += "o";
                    break outer;
                }
            }
            log += "after";
        }
        log += "end";
    }

    static void inWhileLoop(int a, int b) {
        outer: {
            int i = 0;
            while (i < a) {
                if (b == i) {
                    break outer;
                }
                log += "w";
                i++;
            }
            log += "after";
        }
        log += "end";
    }

    static void inDoLoop(int a, int b) {
        outer: {
            int i = 0;
            do {
                if (b == i) { log += "x"; break outer; }
                i++;
            } while (i < a);
            log += "after";
        }
        log += "end";
    }

    static void firstInDoLoop(int a, int b) {
        outer: {
            int i = 0;
            do {
                if (b == i) break outer;
                log += "w";
                i++;
            } while (i < a);
            log += "after";
        }
        log += "end";
    }

    static void besidePlainBreak(int a, int b) {
        outer: {
            for (int i = 0; i < a; i++) {
                log += "i";
                if (b == i) break outer;
                if (i == 2) break;
                log += "n";
            }
            log += "after";
        }
        log += "end";
    }

    static void fromNestedLoops(int a, int b) {
        outer: {
            for (int i = 0; i < a; i++) {
                for (int j = 0; j < b; j++) {
                    if (j == i) break outer;
                    log += "n";
                }
            }
            log += "after";
        }
        log += "end";
    }

    static void plainBreakBeforeElse(int a, int b) {
        if (a > 1) {
            for (int i = 0; i < a; i++) {
                if (b == i) break;
                log += "t";
            }
        } else {
            log += "else";
        }
        log += "end";
    }
}
