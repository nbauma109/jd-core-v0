package jd.core.test;

@SuppressWarnings("all") public class BreakAtEndOfIfInWhile {

    private int left;

    private void keep() {
        left++;
    }

    /** Each 'if' of the loop ends with a 'break', and the code after the loop depends on how it was left. */
    int scan(int[] data, int start, boolean last) {
        int found = -1;
        int i = start;
        while (i > -1) {
            if (!last && i < 2) {
                keep();
                break;
            }
            if (data[i] == 0) {
                found = i;
                break;
            }
            i -= 1;
            if (i < 0) {
                keep();
                break;
            }
        }
        if (last && left > 0) {
            found = -7;
        }
        return found + left;
    }
}
