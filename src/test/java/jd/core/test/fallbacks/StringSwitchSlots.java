package jd.core.test.fallbacks;

/**
 * Switches on strings written by hand with their hash codes, compiled without debug information, so that the variable
 * declared after the switch takes the slot of the copied string.
 */
@SuppressWarnings({"java:S1488", "java:S1301", "java:S131"}) // the shapes of the dispatch are the fixture
public class StringSwitchSlots {

    private String text = " a ";

    int string(int k) {
        int r = k;
        {
            String copy;
            switch ((copy = text).hashCode()) {
                case 97:
                    if (!copy.equals("a")) {
                        break;
                    }
                    r = 1;
                    break;
            }
        }
        String trimmed = text.trim();
        return r + trimmed.length();
    }

    int number(int k) {
        int r = k;
        {
            String copy;
            switch ((copy = text).hashCode()) {
                case 97:
                    if (!copy.equals("a")) {
                        break;
                    }
                    r = 1;
                    break;
            }
        }
        Integer boxed = Integer.valueOf(k);
        return r + boxed.intValue();
    }

    int reassigned(int k) {
        int r = k;
        String copy;
        switch ((copy = text).hashCode()) {
            case 97:
                if (!copy.equals("a")) {
                    break;
                }
                r = 1;
                break;
        }
        copy = copy.trim();
        return r + copy.length();
    }

    int conditionallyReassigned(int k) {
        int r = k;
        String copy;
        switch ((copy = text).hashCode()) {
            case 97:
                if (!copy.equals("a")) {
                    break;
                }
                r = 1;
                break;
        }
        if (k > 0) {
            copy = "";
        }
        return r + copy.length();
    }

    int readByTheLoop(int count) {
        int r = 0;
        int n = count;
        String copy = "";
        do {
            r += copy.length();
            switch ((copy = text).hashCode()) {
                case 97:
                    if (!copy.equals("a")) {
                        break;
                    }
                    r++;
                    break;
            }
        } while (--n > 0);
        return r;
    }

    int inLoop(int count) {
        int r = 0;
        int n = count;
        do {
            String copy;
            switch ((copy = text).hashCode()) {
                case 97:
                    if (!copy.equals("a")) {
                        break;
                    }
                    r++;
                    break;
            }
        } while (--n > 0);
        return r;
    }

    int readByTheHandler() {
        int r = 0;
        String copy;
        switch ((copy = text).hashCode()) {
            case 97:
                if (!copy.equals("a")) {
                    break;
                }
                r++;
                break;
        }
        try {
            copy = text.trim();
        } catch (RuntimeException e) {
            return copy.length();
        }
        return r + copy.length();
    }

    int inTry() {
        int r = 0;
        try {
            String copy;
            switch ((copy = text).hashCode()) {
                case 97:
                    if (!copy.equals("a")) {
                        break;
                    }
                    r++;
                    break;
            }
        } catch (RuntimeException e) {
            return -1;
        }
        return r;
    }

    int readByAnIndex(int[] values) {
        int r = 0;
        String copy;
        switch ((copy = text).hashCode()) {
            case 97:
                if (!copy.equals("a")) {
                    break;
                }
                r++;
                break;
        }
        return r + values[copy.length()];
    }
}
