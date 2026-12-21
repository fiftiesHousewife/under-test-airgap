package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.StandInDatabase;
import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Named copies of every stand-in database, such as a stage's starting rows, saved through the explorer's own
 * connection to each database's server and put back before a POST endpoint runs: kept inside H2 and put back table by
 * table, only the tables changed since (see StageCopies), with keys going on; or, for a copy saved in an earlier run or
 * a table dropped since, from a script of the whole database, from H2's {@code SCRIPT}, everything dropped first.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "A copy's name is a plain name, checked before use")
public final class SavedCopies implements AutoCloseable {

    private static final Pattern PLAIN_NAME = Pattern.compile("[a-z0-9-]+");
    private static final Pattern NOT_PLAIN = Pattern.compile("[^a-z0-9-]+");

    private final Map<String, Connection> databases;
    private final Map<String, StageCopies> stageCopies = new LinkedHashMap<>();
    private final File folder;

    // Each database's connection, by its name, and the folder its scripts are written to
    SavedCopies(final Map<String, Connection> databases, final File folder) {
        this.databases = new LinkedHashMap<>(databases);
        this.folder = folder;
    }

    /**
     * @param standIns the stand-in databases, each through its server
     * @param folder where each copy's script is written; the application's JVM writes it, through its H2 server
     * @return the copies, with a connection open to each database until they are closed
     * @throws SQLException if a server refuses the connection
     */
    public static SavedCopies of(final List<StandInDatabase> standIns, final File folder) throws SQLException {
        if (standIns.isEmpty()) {
            throw new IllegalStateException("airgap: no stand-in database is known, so no copy can be saved");
        }
        final SavedCopies copies = new SavedCopies(new LinkedHashMap<>(), folder);
        try {
            copies.connect(standIns);
        } catch (SQLException unconnected) {
            copies.close();
            throw unconnected;
        }
        return copies;
    }

    private void connect(final List<StandInDatabase> standIns) throws SQLException {
        for (final StandInDatabase standIn : standIns) {
            databases.put(standIn.getDatabase(), standIn.connect());
        }
    }

    /** @param name the copy's name, such as a stage's, replacing one saved before @throws SQLException H2's */
    public void save(final String name) throws SQLException {
        for (final Map.Entry<String, Connection> each : databases.entrySet()) {
            new ConnectionDatabase(each.getValue()).run(Sql.of("SCRIPT TO {}", Sql.text(script(name, each.getKey()))));
            inside(each.getKey()).save(name);
        }
    }

    /** @param name a copy's name @return whether a copy of every database was saved under it, in this run or before */
    public boolean isSaved(final String name) {
        return databases.keySet().stream().allMatch(database -> new File(script(name, database)).isFile());
    }

    /** @param name a copy saved before @throws SQLException what H2 throws */
    public void putBack(final String name) throws SQLException {
        for (final Map.Entry<String, Connection> each : databases.entrySet()) {
            if (!inside(each.getKey()).putBack(name)) {
                runScript(name, each);
            }
        }
    }

    /** @param endpoint one that succeeded from the copy @param name the copy @throws SQLException what H2 throws */
    public void keep(final String endpoint, final String name) throws SQLException {
        for (final String database : databases.keySet()) {
            inside(database).keep(endpoint, name);
        }
    }

    /** @param endpoint one whose rows were kept @return H2's message for each clash @throws SQLException H2's */
    public List<String> add(final String endpoint) throws SQLException {
        final List<String> clashes = new ArrayList<>();
        for (final String database : databases.keySet()) {
            clashes.addAll(inside(database).add(endpoint));
        }
        return clashes;
    }

    private StageCopies inside(final String database) {
        return stageCopies.computeIfAbsent(database, each -> new StageCopies(databases.get(each)));
    }

    // Puts the database back from the copy's script, every object dropped first, and keeps the copy inside it again
    private void runScript(final String name, final Map.Entry<String, Connection> each) throws SQLException {
        final File script = new File(script(name, each.getKey()));
        if (!script.isFile()) {
            throw new IllegalArgumentException(String.format(Locale.ROOT, "airgap: no copy named %s was saved",
                    name));
        }
        final ConnectionDatabase database = new ConnectionDatabase(each.getValue());
        database.run(Sql.of("DROP ALL OBJECTS"));
        database.run(Sql.of("RUNSCRIPT FROM {}", Sql.text(script.getAbsolutePath())));
        inside(each.getKey()).forget();
        inside(each.getKey()).save(name);
    }

    // The copy's script for one database, named for it, so each goes back into the database it was saved from
    private String script(final String name, final String database) {
        if (!PLAIN_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException(String.format(Locale.ROOT,
                    "airgap: a copy's name holds only small letters, digits and hyphens, not %s", name));
        }
        return new File(folder, String.format(Locale.ROOT, "%s-%s.sql", name,
                NOT_PLAIN.matcher(database.toLowerCase(Locale.ROOT)).replaceAll("-"))).getAbsolutePath();
    }

    @Override
    public void close() throws SQLException {
        final Optional<SQLException> first = databases.values().stream().map(SavedCopies::closed)
                .collect(Collectors.toList()).stream().filter(Optional::isPresent).map(Optional::get).findFirst();
        if (first.isPresent()) {
            throw first.get();
        }
    }

    // Closes the connection; what closing it threw, if anything, so every other connection is closed too
    private static Optional<SQLException> closed(final Connection connection) {
        try {
            connection.close();
            return Optional.empty();
        } catch (SQLException unclosed) {
            return Optional.of(unclosed);
        }
    }
}
