package jd.core.test;

import java.util.List;

@SuppressWarnings("all") public class OverloadCastGuards {

    static class Base {
    }

    static class Mid extends Base {
    }

    static class Leaf extends Mid {
    }

    static class Parent {
        static int pick(Leaf leaf, int n) {
            return 1;
        }
    }

    static class Child extends Parent {
        static int pick(Base base, int n) {
            return 2;
        }

        /** The more specific overload is inherited, and the argument is two levels under the parameter. */
        static int viaInherited(Leaf leaf) {
            return pick((Base) leaf, 1);
        }
    }

    static int take(Base base, int n) {
        return 1;
    }

    static int take(Leaf leaf, int n) {
        return 2;
    }

    static int take(Base base, String text) {
        return 3;
    }

    static int take(Leaf leaf, String text, int more) {
        return 4;
    }

    /** The cast hides the overload of the subtype, through a class between the two. */
    static int viaSuper(Leaf leaf) {
        return take((Base) leaf, 1);
    }

    /** The argument has the type of the parameter. */
    static int sameType(Base base) {
        return take(base, 1);
    }

    /** The argument is the result of a call. */
    static int expression() {
        return take(new Leaf(), 1);
    }

    static int fieldArgument(Holder holder) {
        return take((Base) holder.leaf, 1);
    }

    static class Holder {
        Leaf leaf;
    }

    static void put(double value, double other) {
    }

    static void put(int value, int other) {
    }

    static void put(long value) {
    }

    static void put(double value) {
    }

    static void put(long value, double other, int more) {
    }

    /** The other overload does not take the type of the other argument. */
    static void widenedOneOfTwo(int count, double other) {
        put((double) count, other);
    }

    /** No overload takes the type of the operand. */
    static void widened(float value) {
        put((double) value);
    }

    /** An overload which takes more parameters. */
    static void widenedWithOverloadOfOtherArity(long value) {
        put((double) value);
    }

    // The other parameters of the overload are more specific, or not
    static int mixed(Base base, Base other) {
        return 1;
    }

    static int mixed(Leaf leaf, Mid other) {
        return 2;
    }

    static int mixed(Leaf leaf, long other) {
        return 3;
    }

    static int mixedCalls(Leaf leaf, Mid mid, Base base) {
        return mixed((Base) leaf, (Base) mid) + mixed(leaf, mid) + mixed((Base) leaf, base);
    }
}
