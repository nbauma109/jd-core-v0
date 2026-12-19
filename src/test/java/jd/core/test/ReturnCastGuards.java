package jd.core.test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

@SuppressWarnings("all") public class ReturnCastGuards<T> {

    static final Predicate<Object> ANY = o -> true;
    static final Predicate<Object> NONE = o -> false;
    private final LinkedList<T> linked = new LinkedList<>();
    private final List<T> same = new ArrayList<>();
    private final List raw = new ArrayList();

    /** A static field of the class of the result, with other type arguments: a cast is written. */
    static <E> Predicate<E> any() {
        return (Predicate<E>) ANY;
    }

    /** The field has the same type arguments as the result. */
    List<T> sameField() {
        return same;
    }

    /** The field has another class than the result. */
    List<T> otherClass() {
        return linked;
    }

    /** The value is a type variable. */
    T variable(T value) {
        return value;
    }

    /** A creation with two arguments. */
    Map<String, T> twoArguments() {
        return new HashMap<>(4, 0.5f);
    }

    /** A creation without a type variable in the result. */
    List<String> noVariable(Collection<? extends String> strings) {
        return new ArrayList<>(strings);
    }

    /** A creation whose argument has no wildcard. */
    List<T> noWildcard(List<T> source) {
        return new ArrayList<>(source);
    }

    /** A creation whose argument has a wildcard, with the type argument of the result: no cast is needed. */
    List<T> wildcardOfTheResult(Collection<? extends T> source) {
        return new ArrayList<>(source);
    }

    /** A creation whose argument has a wildcard of another type than the result: a cast is written. */
    <E, F extends E> List<E> wildcardOfAnotherType(Collection<? extends F> source) {
        return new ArrayList<>(source);
    }

    /** The field has no type argument. */
    List<T> rawField() {
        return raw;
    }

    /** A creation of a class with several type arguments, one of them a type variable. */
    Map<String, T> oneArgument(Map<String, ? extends T> source) {
        return new HashMap<>(source);
    }

    /** A creation of a class with type arguments, none of them a type variable. */
    Map<String, String> noVariableInArguments(Map<String, ? extends String> source) {
        return new HashMap<>(source);
    }

    /** A plain class has no type argument. */
    String plain() {
        return "";
    }
}
