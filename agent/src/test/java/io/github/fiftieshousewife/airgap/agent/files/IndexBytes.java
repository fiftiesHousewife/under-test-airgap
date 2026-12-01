package io.github.fiftieshousewife.airgap.agent.files;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

// Git index files, written by hand in each version's layout, for the reader's tests.
final class IndexBytes {

    private static final int FIXED_PART = 62;
    private static final int EXTENDED_FLAG = 0x40;

    private IndexBytes() {
    }

    // Version 2, or 3 with each entry's extended flags, with names padded to a multiple of eight bytes.
    static byte[] padded(final int version, final String... names) {
        final ByteArrayOutputStream out = header(version, names.length);
        for (final String name : names) {
            final byte[] text = name.getBytes(StandardCharsets.UTF_8);
            final boolean extended = version == 3;
            final byte[] fixed = new byte[FIXED_PART + (extended ? 2 : 0)];
            fixed[60] = (byte) ((extended ? EXTENDED_FLAG : 0) | text.length >> 8);
            fixed[61] = (byte) text.length;
            out.write(fixed, 0, fixed.length);
            out.write(text, 0, text.length);
            final int length = fixed.length + text.length;
            out.write(new byte[8 - length % 8], 0, 8 - length % 8);
        }
        return out.toByteArray();
    }

    // Version 4: each name as how many characters of the one before to drop, then the rest, ended by a zero byte.
    static byte[] prefixed(final Object... dropsAndRests) {
        final ByteArrayOutputStream out = header(4, dropsAndRests.length / 2);
        for (int i = 0; i < dropsAndRests.length; i += 2) {
            out.write(new byte[FIXED_PART], 0, FIXED_PART);
            for (final int b : (int[]) dropsAndRests[i]) {
                out.write(b);
            }
            final byte[] rest = ((String) dropsAndRests[i + 1]).getBytes(StandardCharsets.UTF_8);
            out.write(rest, 0, rest.length);
            out.write(0);
        }
        return out.toByteArray();
    }

    private static ByteArrayOutputStream header(final int version, final int count) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final byte[] dirc = "DIRC".getBytes(StandardCharsets.US_ASCII);
        out.write(dirc, 0, dirc.length);
        for (final int number : new int[] {version, count}) {
            out.write(new byte[] {(byte) (number >> 24), (byte) (number >> 16), (byte) (number >> 8), (byte) number},
                    0, 4);
        }
        return out;
    }
}
