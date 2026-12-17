package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.testbench.explore.tabledata.TableStates;
import io.github.fiftieshousewife.airgap.testbench.schemas.reading.ReadStatement;
import io.github.fiftieshousewife.airgap.testbench.schemas.reading.StatementReader;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import lombok.Value;

// The tables a request made the application read and write, from the statements it ran (see Statements), so a test
// of it can be given the earlier requests whose writes it read. A statement that inserts, updates, deletes or merges
// writes the first table it names; every table a statement names is read, a written one too, since what a write does
// depends on the rows it finds. Lowercased and sorted; and the data of the tables it read, as it met them.
@Value
final class TableUse {

    private static final Set<String> WRITES = new HashSet<>(Arrays.asList("insert", "update", "delete", "merge"));

    Set<String> reads;
    Set<String> writes;
    Set<String> data;

    static TableUse of(final Collection<String> statements) {
        final Set<String> reads = new TreeSet<>();
        final Set<String> writes = new TreeSet<>();
        for (final String sql : statements) {
            final ReadStatement read = StatementReader.read(sql);
            final List<String> tables = read.getTables();
            tables.forEach(table -> reads.add(table.toLowerCase(Locale.ROOT)));
            if (WRITES.contains(read.getKind()) && !tables.isEmpty()) {
                writes.add(tables.get(0).toLowerCase(Locale.ROOT));
            }
        }
        return new TableUse(reads, writes, new TreeSet<>());
    }

    // The same, with the data of each table it read as it met it (see TableStates)
    TableUse meeting(final TableStates states) {
        return new TableUse(reads, writes, states.metBy(reads, writes));
    }
}
