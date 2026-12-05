package jd.core.test.fallbacks;

/** String switches, and switch expressions passed as arguments after other conditions. */
@SuppressWarnings({ "java:S1172", "java:S1488", "java:S1643", "java:S3358" }) // These shapes are the point
public class StringSwitchArguments {
    static String log = "";
    static int len(int v) { return v; }
    static String two(String p, int v) { return p + v; }
    static int argument(String s) {
        return len(switch (s) { case "a" -> 1; case "b" -> 2; default -> 3; });
    }
    static String second(String s) {
        String r = two("x", switch (s) { case "a" -> 1; case "b" -> 2; default -> 3; });
        return r;
    }
    static String integers(int k) {
        return two("y", switch (k) { case 1 -> 4; case 2 -> 5; default -> 6; });
    }
    static int later(int k) {
        if (k > 0) k++;
        return len(switch (k) { case 1 -> 4; case 2 -> 5; default -> 6; });
    }
    static String after(String s, int k) {
        if (k > 0) log += "k";
        String r = two("z", switch (s) { case "a", "c" -> 1; case "b" -> 2; default -> 3; });
        return r;
    }
    static void statement(String s, int k) {
        log += two("w", k);
        switch (s) {
            case "a": log += k > 0 ? "p" : "q"; break;
            case "b": log += "b"; break;
            default: log += "d";
        }
    }

    static int first(String s) {
        return switch (s) { case "a" -> 1; case "b" -> 2; default -> 3; };
    }

    static int following(int unused, String s) {
        return len(switch (s) { case "a" -> 1; case "b" -> 2; default -> 3; });
    }
}
