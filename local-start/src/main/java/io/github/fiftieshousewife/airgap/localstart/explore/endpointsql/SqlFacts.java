package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * What the SQL of the explorer's requests shows: as a function, the values rows hold in the columns a field is
 * looked up by, and the most characters it may hold; for the last request, the fields whose value a lookup found no
 * row for, those whose value a foreign key refused, and the keys generated. NONE shows nothing, for a run with no SQL
 * record.
 */
public interface SqlFacts extends BiFunction<String, String, Optional<List<String>>> {

    SqlFacts NONE = (ignoredEndpoint, ignoredField) -> Optional.empty();

    default Set<String> lastNotFound() {
        return Collections.emptySet();
    }

    default Set<String> lastKeysRefused() {
        return Collections.emptySet();
    }

    /**
     * @param endpoint the endpoint, as the explorer names it
     * @param field one of its parameters
     * @return the columns its value was looked up by, each as table.column; none while it has reached no lookup
     */
    default List<String> lookedUpBy(final String endpoint, final String field) {
        return Collections.emptyList();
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

    /**
     * @param endpoint the endpoint, as the explorer names it
     * @param field one of its parameters
     * @return the fewest characters a text column its value reached holds; none if it reached none
     */
    default OptionalInt mostCharacters(final String endpoint, final String field) {
        return OptionalInt.empty();
    }

    /**
     * @param endpoint the endpoint, as the explorer names it
     * @param field one of its parameters
     * @param values the values to send it, best first
     * @return each cut to the most characters its value may hold (see UniqueValueMarkers#cut), without repeats
     */
    default List<String> fitting(final String endpoint, final String field, final Collection<String> values) {
        final OptionalInt most = mostCharacters(endpoint, field);
        return most.isPresent() ? values.stream().map(value -> UniqueValueMarkers.cut(value, most.getAsInt()))
                .distinct().collect(Collectors.toList()) : new ArrayList<>(values);
    }

    /**
     * @param endpoint the endpoint, as the explorer names it
     * @param fields its parameters
     * @return the newest value rows offer each field, so a change shows a row it could not reach before
     */
    default String newestOffered(final String endpoint, final Collection<String> fields) {
        return fields.stream().map(field -> apply(endpoint, field).filter(values -> !values.isEmpty())
                .map(values -> values.get(0)).orElse("")).collect(Collectors.joining("\u0000"));
    }

    /**
     * @param endpoint the endpoint, as the explorer names it
     * @return the tables in which its requests' queries found no row
     */
    default Set<String> foundEmpty(final String endpoint) {
        return Collections.emptySet();
    }

    /**
     * @param endpoint the endpoint, as the explorer names it
     * @return the tables in which a query a value it was sent reached found no row, and in which no row has been
     *     seen since: the rows it waits for
     */
    default Set<String> lacking(final String endpoint) {
        return Collections.emptySet();
    }

    default Set<String> lastGenerated() {
        return Collections.emptySet();
    }
}
