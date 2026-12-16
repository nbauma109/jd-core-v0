package jd.core.test;

import java.util.HashMap;
import java.util.Map;

@SuppressWarnings("all") public class LocalVariableNamedLikeAField {
    private static final Map<String, String> factories = new HashMap<>();
    /** A static field read where no method has local variables: the initializer of another field. */
    static final Map<String, String> COPY = new HashMap<>(factories);

    /** The local variable takes the value of the static field of the same name. */
    static int size() {
        final Map<String, String> factories = LocalVariableNamedLikeAField.factories;
        synchronized (factories) {
            return factories.size();
        }
    }

    static int sizeOfTheField() {
        return factories.size();
    }
}
