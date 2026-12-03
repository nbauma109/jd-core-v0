package jd.core.test.fallbacks;

/** Switch expressions which are operands of the value of a case of another one. */
@SuppressWarnings("java:S1488") // The variable assigned the switch expression is part of the decompiled shape
public class SwitchExpressionCaseOperands {

    static String log = "";
    static int len(int v) { return v; }
    static String text(char c) { return "<" + c + ">"; }
    static boolean not(boolean v) { return !v; }

    static String types(int a, int b) {
        String r = switch (a) {
            case 0 -> text(switch (b) { case 0 -> 'x'; case 1 -> 'y'; default -> 'z'; });
            case 1 -> "" + not(switch (b) { case 0 -> true; case 1 -> false; default -> true; });
            default -> "d";
        };
        return r;
    }

    static int twoOperands(int a, int b) {
        int r = switch (a) {
            case 0 -> (switch (b) { case 0 -> 1; case 1 -> 2; default -> 3; }) * 100
                    + switch (b) { case 0 -> 4; case 1 -> 5; default -> 6; };
            default -> 7;
        };
        return r;
    }

    static int deeper(int a, int b) {
        int r = switch (a) {
            case 0 -> 1000 + switch (b) {
                case 0 -> 100 + switch (a + b) { case 0 -> 1; case 1 -> 2; default -> 3; };
                case 1 -> 200;
                default -> 300;
            };
            default -> 7;
        };
        return r;
    }

    static int block(int a, int b) {
        int r = switch (a) {
            case 0 -> {
                log += "block;";
                yield len(switch (b) { case 0 -> 1; case 1 -> 2; default -> 3; }) + 40;
            }
            default -> 7;
        };
        return r;
    }

    static int nestedInCase(int a, int b) {
        int r = switch (a) {
            case 0 -> 10 + switch (b) {
                case 0 -> 1;
                case 1 -> 2;
                default -> 3;
            };
            case 1 -> len(switch (b) {
                case 0 -> 4;
                case 1 -> 7;
                default -> 5;
            });
            default -> 6;
        };
        return r;
    }
}
