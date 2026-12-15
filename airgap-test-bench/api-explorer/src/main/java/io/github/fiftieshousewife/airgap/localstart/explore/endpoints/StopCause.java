package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Why a POST endpoint stopped with no 2xx, as {@code outcome.json} holds it, so the explorer's own failures can
 * be told from the application's. {@code schema}: the stand-in database rejected the application's SQL as naming a
 * table or column its schema lacks, the application's own bug where the schema is its own migrations', else a gap in
 * a schema the loop inferred. {@code server}: a 5xx with no such error. {@code not_sent}: another create wrote no
 * row this one needs. {@code switched_off}: every try of the endpoint responded 404, as a route the application
 * didn't register does to any body, as one a setting turns on. {@code values}: a 4xx to the values the explorer
 * sent, the explorer's to fix, or a stage's where the row a value refers to is missing. The codes read are H2's,
 * as H2 stands in for every database: a table or view not found, with candidates or in an empty database, and a
 * column not found.
 */
public enum StopCause {
    VALUES,
    SCHEMA,
    SERVER,
    NOT_SENT,
    SWITCHED_OFF;

    private static final Set<Integer> NOT_IN_SCHEMA = new HashSet<>(Arrays.asList(42_102, 42_103, 42_104, 42_122));

    static StopCause of(final Next next, final int status, final Collection<Integer> databaseErrors) {
        if (next.getStep() == Next.Step.NOT_SENT) {
            return NOT_SENT;
        }
        if (databaseErrors.stream().anyMatch(NOT_IN_SCHEMA::contains)) {
            return SCHEMA;
        }
        return status / 100 == 5 ? SERVER : VALUES;
    }

    String written() {
        return name().toLowerCase(Locale.ROOT);
    }
}
