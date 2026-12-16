package jd.core.test;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

@SuppressWarnings("all") public class NestedLambdaArgument {
    static void accept(Function<String, String> function) {
    }

    static void sortAll(Map<String, List<String>> map) {
        map.forEach((key, list) -> list.sort((first, second) -> second.length() - first.length()));
    }

    static void sortAllInBlock(Map<String, List<String>> map) {
        map.forEach((key, list) -> {
            list.sort((first, second) -> second.length() - first.length());
        });
    }

    static void lambdaInArgumentOfLambda(List<String> list) {
        list.forEach(x -> accept(y -> y));
    }

    static void withoutParameters(List<String> list) {
        Runnable runnable = () -> list.sort((first, second) -> second.length() - first.length());
    }

    static void assigned(List<String> list) {
        Consumer<List<String>> consumer = l -> l.sort((first, second) -> 0);
    }

    static void inNestedCall(List<String> list) {
        Consumer<List<String>> consumer = l -> l.sort(Comparator.comparing(s -> s));
    }

    static void withoutNestedLambda(List<String> list) {
        Consumer<List<String>> consumer = l -> l.sort(null);
    }
}
