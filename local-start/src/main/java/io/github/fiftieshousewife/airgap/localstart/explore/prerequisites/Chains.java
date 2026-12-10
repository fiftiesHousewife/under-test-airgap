package io.github.fiftieshousewife.airgap.localstart.explore.prerequisites;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The rows an endpoint needs first: each table one of its lookups found empty, unless the table holds rows, with its
// maker and, through the maker's first create, the rows that create needs in turn; a table already in the chain ends it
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
            if (!holdsRows(table) && !seen.contains(table)) {
                needs.add(need(table, fields, seen));
            }
        });
        return needs;
    }

    private boolean holdsRows(final String table) {
        return heldAtStart.contains(table) || makers.isMade(table);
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
