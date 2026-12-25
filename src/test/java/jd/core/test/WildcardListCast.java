package jd.core.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** javac emits no checkcast for these casts, as the erasure does not change. */
public class WildcardListCast<E, F> {
    private Map<E, F> pairs;

    private List<E> elements;
    private Map<String, E> index;

    @SuppressWarnings("unchecked")
    static <T> List<T> narrow(List<?> list) {
        return (List<T>) list;
    }

    @SuppressWarnings("unchecked")
    static <K, V> Map<K, V> narrowMap(Map<?, ?> map) {
        return (Map<K, V>) map;
    }

    @SuppressWarnings("unchecked")
    static <V> Map<String, V> narrowValues(Map<String, ?> map) {
        return (Map<String, V>) map;
    }

    @SuppressWarnings("unchecked")
    static <T> int store(List<?> list) {
        List<T> typed = (List<T>) list;
        return typed.size();
    }

    @SuppressWarnings("unchecked")
    void put(List<?> list) {
        this.elements = (List<E>) list;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    static void putRaw(WildcardListCast box, List<?> list) {
        box.elements = list;
    }

    static Map<?, Integer> source() {
        return null;
    }

    @SuppressWarnings("unchecked")
    static <K> Map<K, String> bridged() {
        return (Map<K, String>) (Map<?, ?>) source();
    }

    @SuppressWarnings("unchecked")
    static <K> Map<K, String> bridgedValue(Map<?, Integer> map) {
        return (Map<K, String>) (Map<?, ?>) map;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    static <U> void putRawMap(WildcardListCast box, Map<String, ?> map) {
        box.index = map;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    static <E> void putRawPairs(WildcardListCast box, Map<E, ?> map) {
        box.pairs = map;
    }

    Map<E, F> pairs() {
        return this.pairs;
    }

    private Map<String, Integer> counts;

    @SuppressWarnings("unchecked")
    static <K> int storeBridged(Map<?, Integer> map) {
        Map<K, String> typed = (Map<K, String>) (Map<?, ?>) map;
        return typed.size();
    }

    @SuppressWarnings("unchecked")
    void putBridged(Map<?, String> map) {
        this.counts = (Map<String, Integer>) (Map<?, ?>) map;
    }

    Map<String, Integer> counts() {
        return this.counts;
    }

    static class Names<N> extends ArrayList<N> {
        private static final long serialVersionUID = 1L;
    }

    @SuppressWarnings("unchecked")
    static <T> List<T> narrowSubtype(ArrayList<?> list) {
        return (List<T>) list;
    }

    @SuppressWarnings("unchecked")
    static <T> Iterable<T> narrowDeclaredSubtype(Names<?> names) {
        return (Iterable<T>) names;
    }

    @SuppressWarnings("unchecked")
    static <K> Map<K, String> narrowSubtypeMap(HashMap<?, String> map) {
        return (Map<K, String>) map;
    }

    static <T> List<T> widen(ArrayList<T> list) {
        return list;
    }

    interface Values<A> {
    }

    static class Rows<R> implements Values<R[]> {
    }

    static Values<?> widenRows(Rows<?> rows) {
        return rows;
    }

    static List<?> wildcards() {
        return null;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    static Runnable putRawLater(WildcardListCast box) {
        return () -> box.elements = wildcards();
    }

    Map<String, E> index() {
        return this.index;
    }

    class Inner<A, B> {
    }

    @SuppressWarnings("unchecked")
    static <K> WildcardListCast<String, String>.Inner<K, ?> bridgedInner(WildcardListCast<String, String>.Inner<?, String> inner) {
        return (WildcardListCast<String, String>.Inner<K, ?>) inner;
    }

    List<E> elements() {
        return this.elements;
    }
}
