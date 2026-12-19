package jd.core.test;

@SuppressWarnings("all") public class ContinueOfTryShapes {

    /** A try with a catch and no finally, ending with a continue, whose catch falls through. */
    static int catchFallingThrough(String s) {
        int n = 0;
        for (int i = 0; i < s.length();) {
            if (s.charAt(i) == '%') {
                try {
                    n += Integer.parseInt(s.substring(i + 1, i + 3), 16);
                    i += 3;
                    continue;
                } catch (RuntimeException e) {
                    n--;
                }
            }
            n++;
            i++;
        }
        return n;
    }

    /** The catch returns: nothing falls through. */
    static int catchReturning(String s) {
        int n = 0;
        for (int i = 0; i < s.length();) {
            if (s.charAt(i) == '%') {
                try {
                    n += Integer.parseInt(s.substring(i + 1, i + 3), 16);
                    i += 3;
                    continue;
                } catch (RuntimeException e) {
                    return -1;
                }
            }
            n++;
            i++;
        }
        return n;
    }

    /** A finally and no catch. */
    static int finallyOnly(String s) {
        int n = 0;
        for (int i = 0; i < s.length();) {
            if (s.charAt(i) == '%') {
                try {
                    n += i + 1 < s.length() ? s.charAt(i + 1) : 0;
                    i += 2;
                    continue;
                } finally {
                    n++;
                }
            }
            n++;
            i++;
        }
        return n;
    }

    /** Two catches, one of them falls through. */
    static int twoCatches(String s) {
        int n = 0;
        for (int i = 0; i < s.length();) {
            if (s.charAt(i) == '%') {
                try {
                    n += Integer.parseInt(s.substring(i + 1, i + 3), 16);
                    i += 3;
                    continue;
                } catch (NumberFormatException e) {
                    n -= 2;
                } catch (IndexOutOfBoundsException e) {
                    return -5;
                } finally {
                    n++;
                }
            }
            n++;
            i++;
        }
        return n;
    }
}
