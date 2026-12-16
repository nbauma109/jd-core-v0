package jd.core.test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@SuppressWarnings("all") public class SlotReuseAfterBlocks {
    /** The iterator of an enhanced for has no entry in the table of the compiler: it takes the slot of a variable which ended. */
    static int reused(List<String> strings, List<Integer> numbers) {
        int total = 0;
        {
            int[] array = {1, 2};
            total += array.length;
        }
        for (String string : strings) {
            total += string.length();
        }
        {
            Object object = numbers;
            total += object.hashCode();
        }
        for (Integer number : numbers) {
            total += number;
        }
        {
            Iterator<String> iterator = strings.iterator();
            total += iterator.hasNext() ? 1 : 0;
        }
        for (String string : strings) {
            total += string.length();
        }
        {
            List<String> copy = new ArrayList<>(strings);
            total += copy.size();
        }
        for (Integer number : numbers) {
            total += number;
        }
        return total;
    }
}
