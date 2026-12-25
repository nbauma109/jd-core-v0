package jd.core.test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** ECJ casts the array iterated by a for-each to the erasure of its type, such as Enum[]. */
public class EnumConstantsForEach {
    static <E extends Enum<E>> Map<String, E> enumMap(Class<E> enumClass) {
        Map<String, E> map = new LinkedHashMap<>();
        for (E e : enumClass.getEnumConstants()) {
            map.put(e.name(), e);
        }
        return map;
    }

    static <T extends Number> int sum(List<T[]> arrays) {
        int sum = 0;
        for (T number : arrays.get(0)) {
            sum += number.intValue();
        }
        return sum;
    }

    static int totalLength(List<String> names) {
        int length = 0;
        for (String name : names.toArray(new String[0])) {
            length += name.length();
        }
        return length;
    }
}
