package io.github.fiftieshousewife.airgap.localstart.explore.prerequisites;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

// Each table's makers: the creates whose 2xx inserted rows into it, then the creates paired with a route that looked
// it up, a create being the POST to the path before the route's path parameter, as /loans for /loans/{loanId}
final class Makers {

    private final Map<String, Set<String>> made = new TreeMap<>();
    private final Map<String, Set<String>> paired = new TreeMap<>();
    private final Set<String> keys;

    Makers(final Collection<MappedEndpoint> endpoints, final Set<String> keys) {
        this.keys = keys;
        for (final MappedEndpoint each : endpoints) {
            if (each.isCreate() && each.succeeded()) {
                each.writes().forEach(table -> made.computeIfAbsent(table, ignored -> new TreeSet<>()).add(each.key()));
            }
            each.pathLookups().forEach((field, tables) -> pairedWith(each.path(), field, tables));
        }
    }

    // The create on the path before the field, if the mapping holds it, as a maker of each table the field reached
    private void pairedWith(final String path, final String field, final Set<String> tables) {
        final String create = "POST " + path.substring(0, path.indexOf("/{" + field + "}"));
        if (keys.contains(create)) {
            tables.forEach(table -> paired.computeIfAbsent(table, ignoredNamed -> new TreeSet<>()).add(create));
        }
    }

    // Whether a create's 2xx inserted rows into the table
    boolean isMade(final String table) {
        return made.containsKey(table);
    }

    Maker of(final String table) {
        if (made.containsKey(table)) {
            return new Maker(made.get(table), Maker.How.MADE);
        }
        return paired.containsKey(table) ? new Maker(paired.get(table), Maker.How.PAIRED) : Maker.bySql();
    }
}
