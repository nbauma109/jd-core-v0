package jd.core.test;

@SuppressWarnings("all") public interface InterfaceWithStaticMethods {
    String name();

    default String described() {
        return "<" + name() + ">";
    }

    static InterfaceWithStaticMethods named(String name) {
        return () -> name;
    }

    private String hidden() {
        return name();
    }

    private static String hiddenStatic(String name) {
        return name;
    }

    static String twice(String name) {
        return hiddenStatic(name) + hiddenStatic(name);
    }
}
