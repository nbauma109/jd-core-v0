package jd.core.test;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;
import java.util.stream.Collectors;

@SuppressWarnings("all") public class CodecPatterns {
    enum Kind { A, B }

    static final boolean[] SHIFT = { false, true, true, false };
    static final Map<Kind, Set<String>> PREFIXES = new EnumMap<>(Kind.class);
    final Kind kind = Kind.A;

    static class Phoneme {
        final String text;
        Phoneme(String text) { this.text = text; }
        String getPhonemeText() { return text; }
    }

    final List<Phoneme> phonemes = new ArrayList<>();

    /** A compound assignment is an operand of a binary operator. */
    static int compoundAssignmentOperand(byte[] b, int off, int crc) {
        int c0 = (b[off] ^ crc) & 0xFF;
        int c1 = (b[off + 1] ^ (crc >>>= 8)) & 0xFF;
        int c2 = (b[off + 2] ^ (crc >>>= 8)) & 0xFF;
        return c0 + c1 + c2 + crc;
    }

    /** An element of a boolean array is a condition. */
    static int booleanArrayElement() {
        int count = 0;
        for (int i = 0; i < SHIFT.length; i++) {
            if (SHIFT[i]) {
                count++;
            }
        }
        return count;
    }

    /** A method reference to a method of a nested class. */
    String methodReferenceToNestedClass() {
        return phonemes.stream().map(Phoneme::getPhonemeText).collect(Collectors.joining("|"));
    }

    /** A method reference to a method of a nested class of another class: its name is qualified. */
    String methodReferenceToNestedClassOfAnotherClass(List<java.util.Map.Entry<String, String>> entries) {
        return entries.stream().map(java.util.Map.Entry::getKey).collect(Collectors.joining("|"));
    }

    /** The generic collection which the loop iterates on is read through a map. */
    String loopOnGenericCollectionOfMap(String input) {
        for (String l : PREFIXES.get(kind)) {
            if (input.startsWith(l + " ")) {
                return l;
            }
        }
        return input;
    }

    /** Two variables of the same name and type, in blocks which do not contain each other. */
    String sameNameInDisjointBlocks(String input, boolean generic) {
        if (generic) {
            int length = "d'".length();
            if (input.startsWith("d'")) {
                String remainder = input.substring(length);
                int start = remainder.indexOf('x');
                remainder = remainder.substring(start);
                String combined = "d" + remainder;
                return "(" + remainder + ")-(" + combined + ")";
            }
            for (String l : PREFIXES.get(kind)) {
                if (input.startsWith(l + " ")) {
                    String remainder = input.substring(l.length() + 1);
                    String combined = l + remainder;
                    return "(" + remainder + ")-(" + combined + ")";
                }
            }
        }
        return input;
    }

    /** A try-with-resources in a lambda. */
    static void tryWithResourcesInLambda(List<String> names, Map<String, String> result) {
        names.forEach(name -> {
            try (Scanner scanner = new Scanner(new StringReader(name))) {
                result.put(name, scanner.next());
            } catch (IllegalStateException e) {
                throw new IllegalStateException("Problem processing " + name, e);
            }
        });
    }

    /**
     * Variables of the same name in blocks which follow each other, and an enhanced for over an array, whose counters have
     * no entry in the table of the compiler and use the slots which the variables before it have left.
     */
    static int sameSlotsAfterTheEndOfVariables(byte[] bytes, boolean strict) {
        int total = 0;
        int length = bytes.length;
        if (strict) {
            int pos = 1;
            for (int i = 0; i < length - 1; i++) {
                int b = bytes[i] & 0xFF;
                pos += b > 10 ? 2 : 1;
            }
            int b = bytes[length - 1] & 0xFF;
            boolean encode = b > 20 && pos > 3;
            pos += encode ? 1 : 0;
            for (int i = length - 1; i < length; i++) {
                b = bytes[i];
                total += b + pos;
            }
        } else {
            for (byte c : bytes) {
                int b = c;
                if (b < 0) {
                    b = 256 + b;
                }
                total += b;
            }
        }
        return total;
    }

    /** The member of a class is named in its header, where the members are not in scope. */
    abstract static class BaseStream<T extends BaseStream<T, B>, B extends BaseStream.AbstractBuilder<T, B>> {
        abstract static class AbstractBuilder<T, B extends AbstractBuilder<T, B>> {
        }
    }

    static class ConcreteStream extends BaseStream<ConcreteStream, ConcreteStream.Builder> {
        static class Builder extends BaseStream.AbstractBuilder<ConcreteStream, Builder> {
        }
    }
}
