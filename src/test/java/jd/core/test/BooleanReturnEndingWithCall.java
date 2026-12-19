package jd.core.test;

import java.nio.charset.Charset;

@SuppressWarnings("all") public class BooleanReturnEndingWithCall {

    private boolean sensitive;

    public BooleanReturnEndingWithCall(boolean sensitive) {
        this.sensitive = sensitive;
    }

    /** An 'and' of two tests ending with a call. */
    public boolean startsWith(String str, String start) {
        return str != null && start != null && str.regionMatches(!sensitive, 0, start, 0, start.length());
    }

    /** A test, then an 'or' ending with a call with a method reference. */
    public static boolean isAlias(Charset charset, String charsetName) {
        return charsetName != null
                && (charset.name().equalsIgnoreCase(charsetName) || charset.aliases().stream().anyMatch(charsetName::equalsIgnoreCase));
    }

    /** The same without a method reference. */
    public static boolean isAliasWithoutReference(Charset charset, String charsetName) {
        return charsetName != null
                && (charset.name().equalsIgnoreCase(charsetName) || charset.aliases().contains(charsetName));
    }

    /** One test and a call. */
    public static boolean oneTest(String str) {
        return str != null && str.isEmpty();
    }
}
