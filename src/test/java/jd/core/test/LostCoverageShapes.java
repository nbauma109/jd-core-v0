package jd.core.test;

import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LostCoverageShapes {

    private abstract static class Strategy {
        abstract boolean matches(int count);
    }

    private static class Closed extends Strategy {
        @Override
        boolean matches(int count) {
            return count > 0;
        }
    }

    @Deprecated(since = "1.0")
    static Object strategy() {
        return new Closed();
    }

    static <E extends Enum<E>> Map<String, E> enumMap(Class<E> enumClass) {
        Map<String, E> map = new LinkedHashMap<>();
        for (E e : enumClass.getEnumConstants()) {
            map.put(e.name(), e);
        }
        return map;
    }

    @SuppressWarnings("unchecked")
    static <T> T deserialize(InputStream stream) {
        try (ObjectInputStream in = new ObjectInputStream(stream)) {
            return (T) in.readObject();
        } catch (ClassNotFoundException | IOException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    static void serialize(Object value, OutputStream stream) {
        try (ObjectOutputStream out = new ObjectOutputStream(stream)) {
            out.writeObject(value);
        } catch (IOException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    @SuppressWarnings("unchecked")
    static int compare(Object lhs, Object rhs, Comparator<?> comparator) {
        Comparator<Object> objects = (Comparator<Object>) comparator;
        return objects.compare(lhs, rhs);
    }

    private static final Map<String, Class<?>> PRIMITIVES = new LinkedHashMap<>();

    static Class<?> load(ClassLoader loader, String name, boolean initialize) throws ClassNotFoundException {
        try {
            Class<?> type;
            if (PRIMITIVES.containsKey(name)) {
                type = PRIMITIVES.get(name);
            } else {
                type = Class.forName(name, initialize, loader);
            }
            return type;
        } catch (ClassNotFoundException ex) {
            int lastDot = name.lastIndexOf('.');
            if (lastDot != -1) {
                try {
                    return load(loader, name.substring(0, lastDot) + '$' + name.substring(lastDot + 1), initialize);
                } catch (ClassNotFoundException ignored) {
                    // the original exception is thrown
                }
            }
            throw ex;
        }
    }

    private abstract static class Diff<T> {
        final String fieldName;

        Diff(String fieldName) {
            this.fieldName = fieldName;
        }

        abstract T getLeft();

        abstract T getRight();
    }

    private final List<Object> diffs = new ArrayList<>();

    LostCoverageShapes append(String fieldName, final boolean lhs, final boolean rhs) {
        if (lhs != rhs) {
            diffs.add(new Diff<Boolean>(fieldName) {
                @Override
                Boolean getLeft() {
                    return Boolean.valueOf(lhs);
                }

                @Override
                Boolean getRight() {
                    return Boolean.valueOf(rhs);
                }
            });
        }
        return this;
    }

    // Single-line bodies followed by blank lines, which the layouter expands
    int size() { return diffs.size(); }




    boolean isEmpty() { return diffs.isEmpty(); }



}
