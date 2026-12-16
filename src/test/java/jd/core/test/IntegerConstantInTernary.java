package jd.core.test;

@SuppressWarnings("all") public class IntegerConstantInTernary {
    /** An int which is a character, or -2: the constant is not a char, which cannot hold it. */
    static int characterOrMinusTwo(Character c) {
        return c == null ? -2 : c.charValue();
    }

    static int characterOrOutOfByteRange(Character c) {
        return c == null ? -200 : c.charValue();
    }

    static int characterOrLargeChar(Character c) {
        return c == null ? 65534 : c.charValue();
    }
}
