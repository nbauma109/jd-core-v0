package jd.core.test;

public class LabeledContinueFromInnerLoop {

    public static int normalize(int[] array, int size, int prefix) {
        outer:
        for (int i = prefix + 2; i < size; i++) {
            if (array[i] == 0) {
                for (int j = i - 4; j >= prefix; j--) {
                    if (array[j] == 1) {
                        size -= i - j;
                        i = j + 1;
                        continue outer;
                    }
                }
                size -= i + 1 - prefix;
                i = prefix + 1;
            }
        }
        return size;
    }

    /** A labeled loop without update, left with a labeled break. */
    public static int labeledBreakOfLoopWithoutUpdate(int[] data) {
        int n = 0;
        outer:
        for (int i = 0;;) {
            for (int j = 0; j < data.length; j++) {
                if (data[j] == i) {
                    break outer;
                }
            }
            n++;
            i++;
            if (i > 5) {
                break;
            }
        }
        return n;
    }
}
