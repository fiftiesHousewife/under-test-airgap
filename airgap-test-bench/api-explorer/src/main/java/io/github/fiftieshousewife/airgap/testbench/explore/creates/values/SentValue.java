package io.github.fiftieshousewife.airgap.testbench.explore.creates.values;

import java.util.Optional;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * A value a create sends one of its fields, with where it came from and how it was fitted to the field's rules, and for
 * a row's key, the row. Values are compared by their texts only, so this has no equality of its own.
 */
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class SentValue {

    @Getter private final String text;
    @Getter private final ValueSource source;
    @Getter private final Fit fit;
    private final RowOrigin rowOrigin;

    /** @param text the text sent @param source where it came from @return the value, sent as it was proposed */
    public static SentValue of(final String text, final ValueSource source) {
        return new SentValue(text, source, Fit.AS_PROPOSED, null);
    }

    /** @param fitted the value fitted to its field's rules @param source where it came from @return the value */
    public static SentValue of(final Fitted fitted, final ValueSource source) {
        final ValueSource chosen = fitted.getFit() == Fit.ALLOWED_VALUE ? ValueSource.OFFERED : source;
        return new SentValue(fitted.getText(), chosen, fitted.getFit(), null);
    }

    /** @param row the row the key belongs to @param source a row's source @return a row's key, with its row */
    public static SentValue ofRow(final RowOrigin row, final ValueSource source) {
        return new SentValue(row.getKey(), source, Fit.AS_PROPOSED, row);
    }

    /**
     * @param fitted this value fitted to its field's rules
     * @return this value where it was sent as proposed; else the fitted text, keeping this source, but no row
     */
    public SentValue fittedTo(final Fitted fitted) {
        return fitted.getFit() == Fit.AS_PROPOSED && fitted.getText().equals(text) ? this : of(fitted, source);
    }

    /**
     * @param rewritten the text it is rewritten to
     * @return the same value, its text reshaped to the one given, so no longer a row's key
     */
    public SentValue reshaped(final String rewritten) {
        return new SentValue(rewritten, source, Fit.RESHAPED, null);
    }

    /** @return the row this key belongs to, for a row's key */
    public Optional<RowOrigin> row() {
        return Optional.ofNullable(rowOrigin);
    }
}
