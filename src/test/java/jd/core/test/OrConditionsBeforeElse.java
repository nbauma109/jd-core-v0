package jd.core.test;

@SuppressWarnings("all") public class OrConditionsBeforeElse {
    static boolean contains(String value, int start, int length, String... criteria) {
        for (String criterion : criteria) {
            if (value.startsWith(criterion, start)) {
                return true;
            }
        }
        return false;
    }

    /** The tests call a method with a variable number of arguments: the arrays are built between the tests. */
    static int handle(String value, StringBuilder result, int index) {
        if (contains(value, index, 4, "TION") || contains(value, index, 3, "TIA", "TCH")) {
            result.append('X');
            index += 3;
        } else if (contains(value, index, 2, "TH") || contains(value, index, 3, "TTH")) {
            if (contains(value, index + 2, 2, "OM", "AM") || contains(value, 0, 4, "VAN ", "VON ")
                    || contains(value, 0, 3, "SCH")) {
                result.append('T');
            } else {
                result.append('0').append('T');
            }
            index += 2;
        } else {
            result.append('T');
            index = contains(value, index + 1, 1, "T", "D") ? index + 2 : index + 1;
        }
        return index;
    }
}
