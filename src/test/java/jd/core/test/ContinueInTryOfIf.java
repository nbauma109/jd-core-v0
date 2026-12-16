package jd.core.test;

import java.io.ByteArrayOutputStream;

@SuppressWarnings("all") public class ContinueInTryOfIf {
    private static int digit(byte b) {
        return Character.digit((char) b, 16);
    }

    /** A 'continue' in the 'try' of the 'if' of a loop, whose 'else' writes the byte. */
    static byte[] decode(byte[] bytes) {
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        for (int i = 0; i < bytes.length; i++) {
            final int b = bytes[i];
            if (b == '=') {
                try {
                    if (bytes[++i] == 13) {
                        if (++i >= bytes.length || bytes[i] != 10) {
                            throw new IllegalStateException("soft line break must be =CRLF");
                        }
                        continue;
                    }
                    final int u = digit(bytes[i]);
                    final int l = digit(bytes[++i]);
                    buffer.write((char) ((u << 4) + l));
                } catch (final ArrayIndexOutOfBoundsException e) {
                    throw new IllegalStateException("Invalid encoding", e);
                }
            } else {
                buffer.write(b);
            }
        }
        return buffer.toByteArray();
    }
}
