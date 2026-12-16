package jd.core.test;

@SuppressWarnings("all") public class SwitchCaseBreakAfterReturningIf {
    enum Mode { ALL, MINIMAL, NONE }

    /** The 'break' of a case which continues with the code after the switch, which starts with the same test. */
    static void quote(Mode mode, String value, boolean newRecord, StringBuilder out) {
        boolean quote = false;
        switch (mode) {
        case ALL:
            quote = true;
            break;
        case NONE:
            out.append("none");
            return;
        case MINIMAL:
            if (value.isEmpty()) {
                if (newRecord) {
                    quote = true;
                }
            } else if (value.charAt(0) <= '#') {
                quote = true;
            }
            if (!quote) {
                out.append(value);
                return;
            }
            break;
        default:
            throw new IllegalStateException("Unexpected mode: " + mode);
        }
        if (!quote) {
            out.append(value);
            return;
        }
        out.append('"').append(value).append('"');
    }
}
