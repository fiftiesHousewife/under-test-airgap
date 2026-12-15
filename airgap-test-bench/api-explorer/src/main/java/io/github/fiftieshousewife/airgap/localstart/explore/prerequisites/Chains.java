package io.github.fiftieshousewife.airgap.localstart.explore.prerequisites;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The rows an endpoint needs first: each table one of its lookups found empty, unless the table held rows at the start,
// with its maker and, through the maker's first create, the rows that create needs in turn. A table already in the
// chain ends it, as does one a create made during the run: the next run starts from the same rows, so it is made
// again, first, but its create needed nothing more
final class Chains {

    private final Map<String, MappedEndpoint> endpoints;
    private final Makers makers;
    private final Set<String> heldAtStart;

    Chains(final Map<String, MappedEndpoint> endpoints, final Makers makers, final Set<String> heldAtStart) {
        this.endpoints = endpoints;
        this.makers = makers;
        this.heldAtStart = heldAtStart;
    }

    List<Need> of(final MappedEndpoint endpoint, final Set<String> seen) {
        final List<Need> needs = new ArrayList<>();
        endpoint.emptyLookups().forEach((table, fields) -> {
            if (!heldAtStart.contains(table) && !seen.contains(table)) {
                needs.add(makers.isMade(table) ? Need.builder().table(table).fields(fields).maker(makers.of(table))
                        .inner(Collections.emptyList()).build() : need(table, fields, seen));
            }
        });
        return needs;
    }

    private Need need(final String table, final Set<String> fields, final Set<String> seen) {
        final Maker maker = makers.of(table);
        final Set<String> further = new HashSet<>(seen);
        further.add(table);
        final MappedEndpoint create = maker.getEndpoints().isEmpty() ? null
                : endpoints.get(maker.getEndpoints().get(0));
        return Need.builder().table(table).fields(fields).maker(maker)
                .inner(create == null ? Collections.emptyList() : of(create, further)).build();
    }
}
