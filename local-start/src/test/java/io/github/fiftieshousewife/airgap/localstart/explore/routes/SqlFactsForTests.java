package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

// What a request's SQL showed, for the budget's tests: the tables every endpoint's queries found no row in, and the
// endpoint that waits for rows in them
final class SqlFactsForTests implements SqlFacts {

    private final Set<String> empty;
    private final String waiting;

    private SqlFactsForTests(final Set<String> empty, final String waiting) {
        this.empty = empty;
        this.waiting = waiting;
    }

    static SqlFacts foundEmpty(final String... tables) {
        return new SqlFactsForTests(new LinkedHashSet<>(Arrays.asList(tables)), "");
    }

    // The endpoint lacks rows in the tables; no other endpoint lacks any
    static SqlFacts lacking(final String endpoint, final String... tables) {
        return new SqlFactsForTests(new LinkedHashSet<>(Arrays.asList(tables)), endpoint);
    }

    @Override
    public Optional<List<String>> apply(final String endpoint, final String field) {
        return Optional.empty();
    }

    @Override
    public Set<String> foundEmpty(final String endpoint) {
        return empty;
    }

    @Override
    public Set<String> lacking(final String endpoint) {
        return endpoint.equals(waiting) ? empty : Collections.emptySet();
    }
}
