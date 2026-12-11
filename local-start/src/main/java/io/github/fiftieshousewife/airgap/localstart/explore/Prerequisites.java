package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.EndpointSqlMapping;
import io.github.fiftieshousewife.airgap.localstart.explore.prerequisites.PrerequisiteMap;
import io.github.fiftieshousewife.airgap.localstart.files.JsonLines;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The prerequisite map, made from the endpoint-to-SQL mapping once the explorer's run ends and written beside it, with
// the tables that held rows as the run started, keeping the needs the map an earlier run wrote there found
final class Prerequisites {

    private static final Pattern STATE_PARTS = Pattern.compile("[/@]");
    private static final int MOST_LINES = 10;

    private Prerequisites() {
    }

    // Writes the endpoint-to-SQL mapping into the folder, then the prerequisite map; record: the run's SQL record.
    // Returns the first rows to make, the most waited on first, at most ten, as the console shows them
    static List<String> written(final Statements statements, final File folder, final File record) throws IOException {
        statements.writeMapping(folder);
        final File mapping = new File(folder, EndpointSqlMapping.FILE);
        final File earlier = new File(folder, PrerequisiteMap.FILE);
        final PrerequisiteMap map = PrerequisiteMap.of(Values.object(JsonText.parse(TextFiles.read(mapping)),
                mapping.getName()), heldAtStart(record)).with(earlier.isFile()
                        ? Values.object(JsonText.parse(TextFiles.read(earlier)), earlier.getName())
                        : Collections.emptyMap());
        TextFiles.write(earlier, map.json() + "\n");
        final List<String> first = map.firstRows();
        return first.subList(0, Math.min(MOST_LINES, first.size())).stream().map(line -> "explore: " + line)
                .collect(Collectors.toList());
    }

    static Set<String> heldAtStart(final File record) throws IOException {
        final Set<String> held = new TreeSet<>();
        JsonLines.texts(StartSnapshot.startLogOf(record), "data").forEach(state -> {
            final String[] parts = STATE_PARTS.split(state, -1);
            if (TableClasses.rowsIn(parts[2]) > 0) {
                held.add(parts[1]);
            }
        });
        return held;
    }
}
