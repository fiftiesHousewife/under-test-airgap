package io.github.fiftieshousewife.airgap.testbench.explore.request;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.NonNull;
import lombok.Value;

/** A field's whole path in a create request, such as {@code charges[0].chargeId}. */
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class FieldPath {

    @NonNull String text;

    /**
     * @param text the path, as a request's values are keyed by it
     * @return the path
     */
    public static FieldPath of(final String text) {
        return new FieldPath(text);
    }

    @Override
    public String toString() {
        return text;
    }
}
