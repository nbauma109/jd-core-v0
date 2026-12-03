package jd.core.test.fallbacks;

/** Breaks leaving, from a switch statement ending an "if" body, a labeled block enclosing the "if". */
@SuppressWarnings({ "java:S126", "java:S128", "java:S131", "java:S1643", "java:S1199" }) // These shapes are the point
public class LabeledBreakOutOfSwitch {

    static String log = "";

    static void single(int a, int b) {
        outer: {
            if (a > 0) {
                switch (b) {
                    case 0:
                        log += "zero;";
                        break outer;
                }
            }
            log += "after;";
        }
        log += "end;";
    }

    static void fallingThrough(int a, int b) {
        outer: {
            if (a > 0) {
                switch (b) {
                    case 0:
                        log += "zero;";
                        break outer;
                    case 1:
                        log += "one;";
                        break;
                }
                log += "switched;";
            }
            log += "after;";
        }
        log += "end;";
    }

    static void withDefault(int a, int b) {
        outer: {
            if (a > 0) {
                switch (b) {
                    case 0:
                        log += "zero;";
                        break outer;
                    case 1:
                        log += "one;";
                        break;
                    default:
                        log += "other;";
                }
                log += "switched;";
            }
            log += "after;";
        }
        log += "end;";
    }

    static void severalExits(int a, int b) {
        outer: {
            if (a > 0) {
                switch (b) {
                    case 0:
                        log += "zero;";
                        break outer;
                    case 1:
                        if (a > 1) {
                            break outer;
                        }
                        log += "one;";
                        break;
                    case 2:
                        log += "two;";
                        break outer;
                }
                log += "switched;";
            } else {
                log += "else;";
            }
            log += "after;";
        }
        log += "end;";
    }

    static void defaultExit(int a, int b) {
        outer: {
            if (a > 0) {
                switch (b) {
                    case 0:
                        log += "zero;";
                        break outer;
                    default:
                        log += "other;";
                        break outer;
                }
            }
            log += "after;";
        }
        log += "end;";
    }

    static void defaultLeaving(int a, int b) {
        outer: {
            if (a > 0) {
                switch (b) {
                    case 0:
                        log += "zero;";
                        break;
                    default:
                        log += "other;";
                        break outer;
                }
                log += "switched;";
            }
            log += "after;";
        }
        log += "end;";
    }

    static void inLoop(int a, int b) {
        for (int i = 0; i < 2; i++) {
            outer: {
                if (a > i) {
                    switch (b) {
                        case 0:
                            log += "zero;";
                            break outer;
                        case 2:
                            log += "two;";
                    }
                }
                log += "after;";
            }
            log += "end;";
        }
    }

    static void toTheEnd(int a, int b) {
        outer: {
            if (a > 0) {
                switch (b) {
                    case 0:
                        log += "zero;";
                        break outer;
                    default:
                        log += "other;";
                        break;
                }
            }
            log += "after;";
        }
    }
}
