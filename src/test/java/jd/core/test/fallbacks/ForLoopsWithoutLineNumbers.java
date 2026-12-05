package jd.core.test.fallbacks;

/** Loops followed by variables reusing the slots of theirs, compiled without line numbers. */
@SuppressWarnings({ "java:S1488", "java:S1643", "java:S127", "java:S1199", "java:S131", "java:S128" }) // These shapes are the point
public class ForLoopsWithoutLineNumbers {
    static String log = "";
    static String reuse(int n) {
        String r = "";
        for (int i = 0; i < n; i++) {
            r += i;
        }
        String after = "z";
        r += after;
        return r;
    }
    static int sum(int n) {
        int total = 0;
        for (int i = 0; i < n; i++) total += i;
        int twice = total * 2;
        return twice;
    }
    static String chars(String s) {
        String r = "";
        for (int i = 0; i < s.length(); i++) {
            int c = s.charAt(i);
            r += c;
        }
        long l = r.length();
        return r + l;
    }
    static String loops(int n) {
        String r = "";
        for (int i = 0; i < n; i++) r += i;
        for (String s = "a"; s.length() < n; s += "a") r += s;
        boolean b = n > 1;
        return r + b;
    }
    static int several(int n) {
        int a = 1;
        int b = 2;
        int total = 3;
        for (int i = 0, j = n; i < j; i++, j--) {
            total += a + b;
        }
        return total + a + b;
    }
    static void labelled(int a, int b) {
        for (int i = 0; i < 2; i++) {
            outer: {
                if (a > i) {
                    switch (b) {
                        case 0:
                            log += "o";
                            break outer;
                        case 2:
                            log += "s";
                    }
                }
                log += "after";
            }
            log += "end";
        }
    }
}
