package jd.core.test;

import java.util.function.Predicate;

/** A method which has the name of the one of the interface, with a parameter which is not its type argument, overrides nothing */
public class OverloadNotOverriding implements Predicate<StringBuilder> {

    @Override
    public boolean test(StringBuilder builder) {
        return test(builder.toString());
    }

    public boolean test(String name) {
        return name.isEmpty();
    }
}
