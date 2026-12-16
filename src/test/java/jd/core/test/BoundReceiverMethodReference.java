package jd.core.test;

import java.util.Iterator;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

@SuppressWarnings("all") public class BoundReceiverMethodReference {
    private String name;

    BoundReceiverMethodReference(String name) {
        this.name = name;
    }

    String value() {
        return name;
    }

    class Inner {
        Supplier<String> outerMethod() {
            return BoundReceiverMethodReference.this::value;
        }

        IntSupplier outerFieldMethod() {
            return BoundReceiverMethodReference.this.name::length;
        }
    }

    IntSupplier fieldMethod() {
        return this.name::length;
    }

    Supplier<String> ownMethod() {
        return this::value;
    }

    static <T> T get(Supplier<T> supplier) {
        return supplier.get();
    }

    Iterator<String> iterator() {
        return new Iterator<String>() {
            @Override
            public boolean hasNext() {
                return name != null;
            }

            @Override
            public String next() {
                String result = null;
                if (hasNext()) {
                    result = get(BoundReceiverMethodReference.this::value);
                }
                return result;
            }
        };
    }
}
