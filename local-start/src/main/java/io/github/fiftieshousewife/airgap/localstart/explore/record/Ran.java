package io.github.fiftieshousewife.airgap.localstart.explore.record;

import io.github.fiftieshousewife.airgap.localstart.explore.record.RecordReader.Recorded;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * A statement run with the values bound to it, by position from 1, none if they were withheld; the rows an update,
 * insert or delete changed, null where the record holds no count; and the error code it failed with, 0 if it ran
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

    /** @return whether it failed as a number it bound was out of its column's range: 22003 or 22004 in H2 */
    public boolean isOutOfRange() {
        return failed == 22003 || failed == 22004;
    }

    /** @return whether it failed as a text it bound was longer than its column holds: 22001 in H2 */
    public boolean isTooLong() {
        return failed == 22001;
    }

    /** @return whether it failed as a value it bound was already in a column kept unique: 23505 in H2 */
    public boolean isUniqueKeyBroken() {
        return failed == 23505;
    }

    /** @return whether it failed as a value in a foreign key's column referred to no row: 23506 in H2 */
    public boolean isKeyRefused() {
        return failed == 23506;
    }
}
