package io.github.fiftieshousewife.airgap.dialects.lexing;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A statement's shape: its text with every literal a {@code ?}, comments gone and spaces made single, so statements
 * that differ only in their values have one shape; the kind of each {@code ?} in order ({@code param}, {@code string},
 * {@code number}, {@code typed:<type>}); and its id, the first 16 hex digits of the text's SHA-256. Or, for a statement
 * that can't be shaped without risk of keeping data, only why it was dropped.
 */
@SuppressFBWarnings(value = "EI_EXPOSE_REP",
        justification = "Its placeholders are an unmodifiable list, made once")
public final class Shape {

    private static final int ID_BYTES = 8;

    private final String text;
    private final List<String> placeholders;
    private final String whyDropped;

    private Shape(final String text, final List<String> placeholders, final String dropped) {
        this.text = text;
        this.placeholders = placeholders;
        this.whyDropped = dropped;
    }

    static Shape of(final String text, final List<String> placeholders) {
        return new Shape(text, Collections.unmodifiableList(new ArrayList<>(placeholders)), null);
    }

    static Shape dropped(final String why) {
        return new Shape(null, Collections.<String>emptyList(), why);
    }

    /** @return the shape's text, or null for a statement dropped */
    public String getText() {
        return text;
    }

    /** @return the kind of each {@code ?}, in order */
    public List<String> getPlaceholders() {
        return placeholders;
    }

    /** @return why the statement was dropped ({@code unlexable}, {@code credentials}, {@code too-long}), or null */
    public String getDropped() {
        return whyDropped;
    }

    /** @return the shape's id, or null for a statement dropped */
    public String getId() {
        if (text == null) {
            return null;
        }
        try {
            final byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            final StringBuilder id = new StringBuilder();
            for (int each = 0; each < ID_BYTES; each++) {
                id.append(Character.forDigit((digest[each] >> 4) & 0xF, 16))
                        .append(Character.forDigit(digest[each] & 0xF, 16));
            }
            return id.toString();
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("this JVM has no SHA-256", missing);
        }
    }
}
