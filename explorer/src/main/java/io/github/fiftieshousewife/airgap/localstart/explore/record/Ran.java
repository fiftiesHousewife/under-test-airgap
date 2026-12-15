package io.github.fiftieshousewife.airgap.localstart.explore.record;

import io.github.fiftieshousewife.airgap.localstart.explore.record.RecordReader.Recorded;
import java.util.List;
import java.util.Optional;
import lombok.Builder;
import lombok.Value;

/**
 * A statement run with the values bound to it, by position from 1; the rows an update, insert or delete changed, null
 * where the record holds no count; and the error code it failed with, 0 if it ran
 */
@Value
@Builder
public class Ran implements Recorded {

    String sql;
    String thread;
    List<BoundValue> bound;
    Integer updated;
    int failed;

    /** @return whether it may have changed rows: it ran, with a count above 0 or no count */
    public boolean isChanging() {
        return failed == 0 && (updated == null || updated > 0);
    }

    /** @return whether it failed as a number it bound was out of its column's range */
    public boolean isOutOfRange() {
        return is(DatabaseErrorKind.OUT_OF_RANGE);
    }

    /** @return whether it failed as a text it bound was longer than its column holds */
    public boolean isTooLong() {
        return is(DatabaseErrorKind.TOO_LONG);
    }

    /** @return whether it failed as a value it bound was already in a column kept unique */
    public boolean isUniqueKeyBroken() {
        return is(DatabaseErrorKind.UNIQUE);
    }

    /** @return whether it failed as it bound a NULL to a column that must hold a value */
    public boolean isNullRefused() {
        return is(DatabaseErrorKind.NOT_NULL);
    }

    /** @return whether it failed as a value it bound broke a CHECK constraint */
    public boolean isCheckBroken() {
        return is(DatabaseErrorKind.CHECK);
    }

    /** @return whether it failed as a value in a foreign key's column referred to no row */
    public boolean isKeyRefused() {
        return is(DatabaseErrorKind.PARENT_MISSING);
    }

    /** @return the kind of failure its error code shows, if the table of codes holds it (see DatabaseErrors) */
    public Optional<DatabaseErrorKind> errorKind() {
        return failed == 0 ? Optional.empty() : DatabaseErrors.kindOf(failed);
    }

    private boolean is(final DatabaseErrorKind kind) {
        return errorKind().filter(kind::equals).isPresent();
    }
}
