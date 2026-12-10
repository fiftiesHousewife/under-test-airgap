package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;

/**
 * What the SQL of the explorer's requests shows: as a function, the values rows hold in the columns a field is
 * looked up by; for the last request, the fields whose value a lookup found no row for, those whose value a foreign
 * key refused, and the keys generated.
 */
public interface SqlFacts extends BiFunction<String, String, Optional<List<String>>> {

    default Set<String> lastNotFound() {
        return Collections.emptySet();
    }

    default Set<String> lastKeysRefused() {
        return Collections.emptySet();
    }

    /**
     * @param trusted those of the fields a lookup found no row for that the response trusts (see MissingRows#trusted)
     * @return the fields the last request's SQL shows name no row: each a foreign key refused, and each trusted
     */
    default Set<String> noRowFor(final UnaryOperator<Set<String>> trusted) {
        final Set<String> fields = new LinkedHashSet<>(lastKeysRefused());
        fields.addAll(trusted.apply(lastNotFound()));
        return fields;
    }

    default Set<String> lastGenerated() {
        return Collections.emptySet();
    }
}
