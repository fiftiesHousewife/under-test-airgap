package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// The parts of ASN.1's DER encoding a certificate is written in: each value as its tag, its length, then its bytes
final class Der {

    static final int SEQUENCE = 0x30;
    static final int SET = 0x31;
    private static final int INTEGER = 0x02;
    private static final int BIT_STRING = 0x03;
    private static final int OCTET_STRING = 0x04;
    private static final int NULL = 0x05;
    private static final int OID = 0x06;
    private static final int UTF8 = 0x0C;
    private static final int UTC_TIME = 0x17;
    private static final int SHORT_LENGTH = 0x80;
    private static final int SEVEN_BITS = 0x7F;
    private static final int FIRST_ARC = 40;
    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyMMddHHmmss'Z'", Locale.ROOT)
            .withZone(ZoneOffset.UTC);

    private Der() {
    }

    static byte[] tagged(final int tag, final byte[]... parts) {
        final ByteArrayOutputStream content = new ByteArrayOutputStream();
        for (final byte[] part : parts) {
            content.write(part, 0, part.length);
        }
        final ByteArrayOutputStream whole = new ByteArrayOutputStream();
        whole.write(tag);
        final byte[] length = length(content.size());
        whole.write(length, 0, length.length);
        whole.write(content.toByteArray(), 0, content.size());
        return whole.toByteArray();
    }

    static byte[] number(final BigInteger value) {
        return tagged(INTEGER, value.toByteArray());
    }

    static byte[] nothing() {
        return tagged(NULL);
    }

    static byte[] text(final String value) {
        return tagged(UTF8, value.getBytes(StandardCharsets.UTF_8));
    }

    static byte[] time(final Instant at) {
        return tagged(UTC_TIME, UTC.format(at).getBytes(StandardCharsets.US_ASCII));
    }

    static byte[] bits(final byte[] value) {
        return tagged(BIT_STRING, new byte[] {0}, value);
    }

    static byte[] octets(final byte[] value) {
        return tagged(OCTET_STRING, value);
    }

    // An object identifier, such as 2.5.4.3: the first two arcs in one byte, each other in base 128
    static byte[] objectId(final String dotted) {
        final String[] arcs = dotted.split("\\.");
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        encoded.write(Integer.parseInt(arcs[0]) * FIRST_ARC + Integer.parseInt(arcs[1]));
        for (int at = 2; at < arcs.length; at++) {
            final byte[] arc = base128(Long.parseLong(arcs[at]));
            encoded.write(arc, 0, arc.length);
        }
        return tagged(OID, encoded.toByteArray());
    }

    private static byte[] base128(final long value) {
        final ByteArrayOutputStream reversed = new ByteArrayOutputStream();
        long left = value;
        do {
            reversed.write((int) (left & SEVEN_BITS) | (reversed.size() == 0 ? 0 : SHORT_LENGTH));
            left >>>= 7;
        } while (left > 0);
        final byte[] bytes = reversed.toByteArray();
        final byte[] ordered = new byte[bytes.length];
        for (int at = 0; at < bytes.length; at++) {
            ordered[at] = bytes[bytes.length - 1 - at];
        }
        return ordered;
    }

    // Below 128, the length itself; else 0x80 plus how many bytes follow, then the length in them
    private static byte[] length(final int length) {
        if (length < SHORT_LENGTH) {
            return new byte[] {(byte) length};
        }
        final byte[] bytes = BigInteger.valueOf(length).toByteArray();
        final int skip = bytes[0] == 0 ? 1 : 0;
        final byte[] encoded = new byte[bytes.length - skip + 1];
        encoded[0] = (byte) (SHORT_LENGTH | (bytes.length - skip));
        System.arraycopy(bytes, skip, encoded, 1, bytes.length - skip);
        return encoded;
    }
}
