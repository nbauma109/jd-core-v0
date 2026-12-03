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

    static String copied(String value) {
        boolean first = !value.isEmpty();
        boolean second = first;
        return "" + second;
    }

    static String incremented(int[] values) {
        int next = values[0];
        String result = "" + next++;
        return result + ++next;
    }

    static String reusedThenCopied() {
        String result;
        {
            int count = 1;
            count += 1000;
            result = "" + count;
            System.out.print("");
        }
        {
            byte small = 3;
            byte copy = small;
            result += "" + copy;
            System.out.print("");
        }
        return result;
    }

    static String reused() {
        String result;
        {
            int count = 1;
            count += 1000;
            result = "" + count;
            System.out.print("");
        }
        {
            byte small = 3;
            result += "" + small;
            System.out.print("");
        }
        return result;
    }
}
