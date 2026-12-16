package jd.core.test;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("all") public class ForeignStaticFieldCast {
    static List<String> values = new ArrayList<>();

    /** The field of the other class has the name of the field of this class, and other type arguments. */
    static int length() {
        return ((String) ForeignStaticFieldOwner.values.get(0)).length();
    }

    static int own() {
        return values.get(0).length();
    }
}
