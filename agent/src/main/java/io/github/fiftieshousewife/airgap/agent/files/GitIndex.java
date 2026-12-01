package io.github.fiftieshousewife.airgap.agent.files;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * Reads the paths a git index lists: the files in source control, as git itself last saw them, staged ones included.
 * Read from the index file's bytes, so no git program is started. Versions 2, 3 and 4 of the format are read; in
 * version 4 each path is written as how much of the one before it to keep, and the rest.
 */
public final class GitIndex {

    private static final int HEADER = 12;
    private static final int VERSION_AT = 4;
    private static final int COUNT_AT = 8;
    private static final int INT_BYTES = 4;
    private static final int FIXED_PART = 62;
    private static final int FLAGS_OFFSET = 60;
    private static final int EXTENDED_FLAG = 0x4000;
    private static final int PADDING = 8;
    private static final int LAST_VERSION = 4;
    private static final int BYTE = 0xFF;
    private static final int BITS_IN_A_BYTE = 8;
    private static final int LOW_SEVEN_BITS = 0x7F;
    private static final int MORE_FOLLOWS = 0x80;
    private static final int SEVEN = 7;

    private final byte[] bytes;
    private final int version;
    private int at = HEADER;
    private String previous = "";

    private GitIndex(final byte[] bytes) {
        this.bytes = bytes;
        this.version = number(VERSION_AT);
    }

    /**
     * @param index the index file's bytes
     * @return each path it lists, relative to the top of the working tree with {@code /} between folders; or
     *     {@code null} if the bytes aren't an index this can read
     */
    public static Set<String> paths(final byte[] index) {
        if (!isIndex(index)) {
            return null;
        }
        final GitIndex reader = new GitIndex(index);
        try {
            return reader.version < 2 || reader.version > LAST_VERSION ? null
                    : reader.entries(reader.number(COUNT_AT));
        } catch (IndexOutOfBoundsException cutShort) {
            return null;
        }
    }

    private static boolean isIndex(final byte[] index) {
        return index.length >= HEADER && "DIRC".equals(new String(index, 0, INT_BYTES, StandardCharsets.US_ASCII));
    }

    private Set<String> entries(final int count) {
        final Set<String> paths = new HashSet<>();
        for (int i = 0; i < count; i++) {
            paths.add(entry());
        }
        return paths;
    }

    private String entry() {
        final int start = at;
        final int flags = (bytes[start + FLAGS_OFFSET] & BYTE) << BITS_IN_A_BYTE
                | bytes[start + FLAGS_OFFSET + 1] & BYTE;
        at = start + FIXED_PART + (version >= 3 && (flags & EXTENDED_FLAG) != 0 ? 2 : 0);
        previous = version == LAST_VERSION ? prefixed() : padded(start);
        return previous;
    }

    // Version 2 and 3: the name, then one to eight zero bytes, to a multiple of eight from the entry's start.
    private String padded(final int start) {
        final int end = zeroFrom(at);
        final String name = new String(bytes, at, end - at, StandardCharsets.UTF_8);
        at = start + (end - start + PADDING) / PADDING * PADDING;
        return name;
    }

    private int zeroFrom(final int from) {
        int end = from;
        while (bytes[end] != 0) {
            end++;
        }
        return end;
    }

    // Version 4: how many characters of the previous name to drop, then the rest of this one, ended by a zero byte.
    private String prefixed() {
        final int drop = (int) offset();
        final int end = zeroFrom(at);
        final String rest = new String(bytes, at, end - at, StandardCharsets.UTF_8);
        at = end + 1;
        return previous.substring(0, previous.length() - drop) + rest;
    }

    // Git's variable-length number: seven bits a byte, each byte after the first adding one before shifting.
    private long offset() {
        int c = bytes[at++] & BYTE;
        long value = c & LOW_SEVEN_BITS;
        while ((c & MORE_FOLLOWS) != 0) {
            c = bytes[at++] & BYTE;
            value = (value + 1 << SEVEN) + (c & LOW_SEVEN_BITS);
        }
        return value;
    }

    private int number(final int offset) {
        int value = 0;
        for (int i = 0; i < INT_BYTES; i++) {
            value = value << BITS_IN_A_BYTE | bytes[offset + i] & BYTE;
        }
        return value;
    }
}
