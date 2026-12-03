package jd.core.test.fallbacks;

/** Switch expressions with a single case besides the default one, inside a case of another one. */
@SuppressWarnings({ "java:S131", "java:S1488", "java:S1643" }) // These statements are part of the decompiled shapes
public class SingleCaseNestedSwitch {

    static String log = "";
    static int len(int v) { return v; }
    static String text(char c) { return "<" + c + ">"; }

    static int argument(int a, int b) {
        int r = switch (a) {
            case 0 -> len(switch (b) { case 0 -> 4; default -> 5; });
            default -> 6;
        };
        return r;
    }

    static int operand(int a, int b) {
        int r = switch (a) {
            case 0 -> 10 + switch (b) { case 0 -> 4; default -> 5; };
            default -> 6;
        };
        return r;
    }

    static int value(int a, int b) {
        int r = switch (a) {
            case 0 -> switch (b) { case 0 -> 4; default -> 5; };
            default -> 6;
        };
        return r;
    }

    static String character(int a, int b) {
        String r = switch (a) {
            case 0 -> text(switch (b) { case 3 -> 'x'; default -> 'y'; });
            default -> "d";
        };
        return r;
    }

    static int labels(int a, int b) {
        int r = switch (a) {
            case 0 -> len(switch (b) { case 1, 2 -> 4; default -> 5; });
            default -> 6;
        };
        return r;
    }

    static int block(int a, int b) {
        int r = switch (a) {
            case 0 -> len(switch (b) {
                case 0 -> {
                    log += "zero;";
                    yield 4;
                }
                default -> 5;
            });
            default -> 6;
        };
        return r;
    }

    static void statement(int a, int b) {
        switch (a) {
            case 0:
                switch (b) {
                    case 0:
                        log += "inner;";
                        break;
                }
                break;
            default:
                log += "outer;";
        }
    }

    static void unbroken(int a, int b) {
        switch (a) {
            case 0:
                switch (b) {
                    case 0:
                        log += "unbroken;";
                }
                break;
            default:
                log += "outer;";
        }
    }

    static void looping(int a, int b) {
        for (int i = 0; i < b; i++) {
            log += i;
            switch (a) {
                case 0:
                    log += "looping;";
            }
        }
    }

    static int throwing(int a, int b) {
        int r = switch (a) {
            case 0 -> switch (b) { case 0 -> 4; default -> throw new IllegalStateException(); };
            default -> 6;
        };
        return r;
    }
}
