package jd.core.test;

@SuppressWarnings("all") public class SwitchCaseAssigningAVariableInBranches {
    enum Alignment { LEFT, CENTER, RIGHT }

    /** The variables of a case are assigned in the branches of a test, and read after it. */
    static String pad(Alignment alignment, int maxWidth, int indent, boolean addIndent, String text) {
        String indentPad;
        String rest;
        StringBuilder sb = new StringBuilder();
        switch (alignment) {
        case CENTER:
            int padLen = maxWidth == Integer.MAX_VALUE ? (addIndent ? indent : 0) : maxWidth - text.length();
            int left = padLen / 2;
            indentPad = " ".repeat(left);
            rest = " ".repeat(padLen - left);
            sb.append(indentPad).append(text).append(rest);
            break;
        case LEFT:
        case RIGHT:
        default:
            if (maxWidth == Integer.MAX_VALUE) {
                indentPad = addIndent ? " ".repeat(indent) : "";
                rest = "";
            } else {
                int restLen = maxWidth - text.length();
                if (addIndent && restLen > indent) {
                    indentPad = " ".repeat(indent);
                    restLen -= indent;
                } else {
                    indentPad = "";
                }
                rest = " ".repeat(restLen);
            }
            if (alignment == Alignment.LEFT) {
                sb.append(indentPad).append(text).append(rest);
            } else {
                sb.append(indentPad).append(rest).append(text);
            }
            break;
        }
        return sb.toString();
    }
}
