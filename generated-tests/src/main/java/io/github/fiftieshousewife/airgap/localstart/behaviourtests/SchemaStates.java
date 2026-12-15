package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.files.JsonLines;
import io.github.fiftieshousewife.airgap.localstart.secondstart.StartChecks;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The changes to a schema a test replays: only for a behaviour that read or wrote a table the application didn't hold
// as the explorer started, one made since, or whose request names one, as an application that looks a table up by its
// metadata does; so a test of anything else neither replays them nor makes its revert put back the whole database.
// With no start log, every behaviour keeps them.
final class SchemaStates {

    private static final String SCHEMA = "/~schema@";

    private final Set<String> atStart;
    private final Set<String> madeSince;

    private SchemaStates(final Set<String> atStart, final Set<String> madeSince) {
        this.atStart = atStart;
        this.madeSince = madeSince;
    }

    // kept: the folder the behaviours are kept in, with the explorer's start log; explored: every behaviour kept
    static SchemaStates of(final File kept, final List<?> explored) throws IOException {
        final File startLog = StartChecks.startLogIn(kept);
        final Set<String> atStart = startLog == null ? new HashSet<>()
                : new HashSet<>(JsonLines.texts(startLog, "table"));
        final Set<String> madeSince = explored.stream().map(each -> (Map<?, ?>) each)
                .flatMap(each -> Stream.concat(Values.texts(each, "reads").stream(),
                        Values.texts(each, "writes").stream()))
                .filter(table -> !atStart.contains(table)).collect(Collectors.toSet());
        return new SchemaStates(atStart, madeSince);
    }

    void keptWhereMet(final Map<Object, Object> behaviour) {
        if (!atStart.isEmpty() && !namesATableMadeSince(behaviour)) {
            behaviour.put("data", Values.texts(behaviour, "data").stream().filter(state -> !state.contains(SCHEMA))
                    .collect(Collectors.toList()));
        }
    }

    private boolean namesATableMadeSince(final Map<?, ?> behaviour) {
        final String request = String.valueOf(behaviour.get("request")).toLowerCase(Locale.ROOT);
        return Values.texts(behaviour, "reads").stream().anyMatch(table -> !atStart.contains(table))
                || Values.texts(behaviour, "writes").stream().anyMatch(table -> !atStart.contains(table))
                || madeSince.stream().anyMatch(table -> request.contains(table.toLowerCase(Locale.ROOT)));
    }
}
