package jd.core.test.fallbacks;

/**
 * Without debug information, only the descriptor of the concatenation tells the type of a local variable holding a
 * boolean, a char, a byte or a short.
 */
public class ConcatenatedIntegers {

    static String negation(String value) {
        boolean other = !value.equals("a");
        System.out.print("");
        return other + "," + other;
    }

    static String constants() {
        boolean flag = true;
        char letter = 'x';
        byte small = 3;
        short medium = 4;
        int large = 1;
        System.out.print("");
        return "" + flag + letter + small + medium + large;
    }

    static String parameters(boolean flag, int count) {
        count += 2;
        return "" + flag + count;
    }

    static String reused() {
        String result;
        {
            boolean flag = true;
            result = "" + flag;
            System.out.print("");
        }
        {
            int count = 5;
            result += "" + count;
            System.out.print("");
        }
        return result;
    }
}
