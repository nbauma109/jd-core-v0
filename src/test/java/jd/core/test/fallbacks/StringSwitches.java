package jd.core.test.fallbacks;

/** Switches on strings, as statements and as expressions. */
// Nested operators and values stored before being returned are the shapes under test
@SuppressWarnings({ "java:S1488", "java:S3358", "java:S9358", "java:S1301", "java:S131", "java:S128" })
public class StringSwitches {
    static int failures;
    static StringBuilder log = new StringBuilder();

    static int work(int i) {
        if ((failures & i) != 0) {
            throw new IllegalStateException("w" + i);
        }
        log.append(i);
        return i;
    }

    static String name(int k) {
        return k == 0 ? "a" : k == 1 ? "b" : k == 2 ? "Aa" : k == 3 ? "BB" : "zz";
    }

    static int returned(int k) {
        return switch (name(k)) {
            case "a" -> 1;
            case "b" -> work(2);
            default -> 4;
        };
    }

    static int assigned(int k) {
        int r = switch (name(k)) {
            case "a" -> 1;
            case "b" -> 2;
            default -> 4;
        };
        return r;
    }

    static int throwing(int k) {
        return switch (name(k)) {
            case "a" -> 1;
            case "b" -> 2;
            default -> throw new IllegalArgumentException();
        };
    }

    static int conditional(int k) {
        return switch (name(k)) {
            case "a" -> k > 0 ? 1 : 2;
            default -> 4;
        };
    }

    static int statement(int k) {
        int r = 0;
        switch (name(k)) {
            case "a":
                r = 1;
                break;
            case "b":
                r = 2;
                break;
            default:
                r = 4;
        }
        return r;
    }

    static int withoutDefault(int k) {
        int r = 0;
        switch (name(k)) {
            case "a":
                r = 1;
                break;
            case "b":
                r = 2;
                break;
        }
        return r;
    }

    static int fallingThrough(int k) {
        int r = 0;
        switch (name(k)) {
            case "a":
                r = 1;
            case "b":
                r += 2;
                break;
            default:
                r = 4;
        }
        return r;
    }

    static int sameHash(int k) {
        int r = 0;
        switch (name(k)) {
            case "Aa":
                r = 1;
                break;
            case "BB":
                r = 2;
                break;
            default:
                r = 4;
        }
        return r;
    }

    static void effects(int k) {
        switch (name(k)) {
            case "a" -> work(1);
            default -> work(2);
        }
    }

    static int emptyCase(int k) {
        int r = 0;
        switch (name(k)) {
            case "a":
                break;
            case "b":
                r = 2;
                break;
            default:
                r = 4;
        }
        return r;
    }

    static int conditionalCase(int k) {
        int r = 0;
        switch (name(k)) {
            case "a":
                if (k > 0) {
                    r = 1;
                }
                break;
            case "b":
                if (name(k).isEmpty()) {
                    r = 2;
                }
                break;
            default:
                r = 4;
        }
        return r;
    }

    static int lengths(int k) {
        StringBuilder builder = new StringBuilder(name(k));
        switch (builder.length()) {
            case 1:
                return 1;
            default:
                return 2;
        }
    }

    static int hashed(int k) {
        String text;
        switch ((text = name(k)).hashCode()) {
            case 97:
                return 1;
            default:
                return text.length();
        }
    }

    static int equalityAfterDispatch(int k) {
        String text = name(k);
        String other = name(k + 1);
        switch (text) {
            case "a":
                if (other.equals("x")) {
                    return 1;
                }
                return 2;
            case "b":
                return other.equals("y") ? 3 : 4;
            default:
                return 5;
        }
    }

    static int equalityTernary(int k) {
        String text = name(k);
        String other = name(k + 1);
        switch (text) {
            case "a":
                k++;
                break;
            default:
                k--;
        }
        return other.equals("z") ? 6 : k;
    }

    static int hashedEquality(int k) {
        String text;
        switch ((text = name(k)).hashCode()) {
            case 97:
                if (text.equals("a")) {
                    return 1;
                }
                return 2;
            default:
                return 3;
        }
    }

    static int mismatchedHash(int k) {
        int r = 3;
        String text;
        switch ((text = name(k)).hashCode()) {
            case 98:
                if (!text.equals("a")) {
                    break;
                }
                r = 1;
                break;
        }
        return r;
    }

    static int classConstant(int k) {
        int r = 3;
        String text;
        switch ((text = name(k)).hashCode()) {
            case 97:
                if (!text.equals(String.class)) {
                    break;
                }
                r = 1;
                break;
        }
        return r;
    }

    static int usedAfterDispatch(int k) {
        int r = 3;
        String text;
        switch ((text = name(k)).hashCode()) {
            case 97:
                if (!text.equals("a")) {
                    break;
                }
                r = text.length();
                break;
        }
        return r + text.length();
    }
}
