package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * What the SQL of the explorer's requests shows: as a function, the values rows hold in the columns a field is
 * looked up by; for the last request, the fields whose value a lookup found no row for, and the keys generated.
 */
public interface SqlFacts extends BiFunction<String, String, Optional<List<String>>> {

    default Set<String> lastNotFound() {
        return Collections.emptySet();
    }

    default Set<String> lastGenerated() {
        return Collections.emptySet();
    }
}
