package jd.core.test;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

@SuppressWarnings("all") public class ContinueAtEndOfTryBeforeFallThrough {

    /** The 'try' of the 'if' ends with a 'continue', the 'catch' falls through to the statement after the 'if'. */
    static String decodeUrl(final String url) {
        final int n = url.length();
        final StringBuilder builder = new StringBuilder();
        final ByteBuffer byteBuffer = ByteBuffer.allocate(n);
        for (int i = 0; i < n;) {
            if (url.charAt(i) == '%') {
                try {
                    do {
                        final byte octet = (byte) Integer.parseInt(url.substring(i + 1, i + 3), 16);
                        byteBuffer.put(octet);
                        i += 3;
                    } while (i < n && url.charAt(i) == '%');
                    continue;
                } catch (final RuntimeException ignored) {
                    // malformed octet: append the characters literally
                } finally {
                    if (byteBuffer.position() > 0) {
                        byteBuffer.flip();
                        builder.append(StandardCharsets.UTF_8.decode(byteBuffer).toString());
                        byteBuffer.clear();
                    }
                }
            }
            builder.append(url.charAt(i++));
        }
        return builder.toString();
    }
}
