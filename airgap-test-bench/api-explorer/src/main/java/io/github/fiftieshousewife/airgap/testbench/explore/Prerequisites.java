package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.EndpointSqlMapping;
import io.github.fiftieshousewife.airgap.testbench.explore.prerequisites.PrerequisiteMap;
import io.github.fiftieshousewife.airgap.testbench.explore.tabledata.StartSnapshot;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.TableClasses;
import io.github.fiftieshousewife.airgap.testbench.files.JsonLines;
import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The prerequisite map, made from the endpoint-to-SQL mapping once the explorer's run ends and written beside it, with
// the tables that held rows as the run started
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
        final PrerequisiteMap map = PrerequisiteMap.of(Values.object(JsonText.parse(TextFiles.read(mapping)),
                mapping.getName()), heldAtStart(record));
        TextFiles.write(new File(folder, PrerequisiteMap.FILE), map.json() + "\n");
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
