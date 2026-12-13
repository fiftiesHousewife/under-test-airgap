package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.Collections;
import java.util.Set;
import lombok.Builder;
import lombok.Value;

/**
 * What the SQL of the explorer's last request showed: the fields whose value a lookup found no row for, those whose
 * value a foreign key refused, the keys its inserts generated, and whether a statement broke a unique key, as a value
 * already taken in the run's data does.
 */
@Value
@Builder
public class LastRequest {

    @Builder.Default Set<String> notFound = Collections.emptySet();
    @Builder.Default Set<String> keysRefused = Collections.emptySet();
    @Builder.Default Set<String> generated = Collections.emptySet();
    boolean uniqueKeyBroken;
}
