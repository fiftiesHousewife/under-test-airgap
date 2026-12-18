package io.github.fiftieshousewife.airgap.testbench.explore.request;

import io.github.fiftieshousewife.airgap.testbench.openapi.errors.FieldPaths;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.NonNull;
import lombok.Value;

/** A field's whole path in a create request, such as {@code charges[0].chargeId}. */
@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class FieldPath implements Comparable<FieldPath> {

    @NonNull String text;

    /**
     * @param text the path, as a request's values are keyed by it
     * @return the path
     */
    public static FieldPath of(final String text) {
        return new FieldPath(text);
    }

    /** @return its last name, its indexes left off: {@code chargeId} for {@code charges[0].chargeId} */
    public String lastPart() {
        return FieldPaths.lastName(text);
    }

    @Override
    public int compareTo(final FieldPath other) {
        return text.compareTo(other.text);
    }

    @Override
    public String toString() {
        return text;
    }
}
