package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.StandInDatabase;
import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Named copies of every stand-in database, such as a stage's starting rows, saved through the explorer's own
 * connection to each database's server and put back before a POST endpoint runs. A copy is a script of the whole
 * database, from H2's {@code SCRIPT}. Putting it back drops everything in the database and runs the script, so rows,
 * keys, sequences and any change to the schema all go back to the copy.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "A copy's name is a plain name, checked before use")
public final class SavedCopies implements AutoCloseable {

    private static final Pattern PLAIN_NAME = Pattern.compile("[a-z0-9-]+");
    private static final Pattern NOT_PLAIN = Pattern.compile("[^a-z0-9-]+");

    private final Map<String, Connection> databases;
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
            throw new IllegalStateException("airgap: no stand-in database is known, so no copy can be saved or"
                    + " put back");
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

    /**
     * @param name the copy's name, such as a stage's; a copy saved before under the name is replaced
     * @throws SQLException what H2 throws
     */
    public void save(final String name) throws SQLException {
        for (final Map.Entry<String, Connection> database : databases.entrySet()) {
            new ConnectionDatabase(database.getValue()).run(Sql.of("SCRIPT TO {}",
                    Sql.text(script(name, database.getKey()))));
        }
    }

    /** @param name a copy's name @return whether a copy of every database was saved under it, in this run or before */
    public boolean isSaved(final String name) {
        return databases.keySet().stream().allMatch(database -> new File(script(name, database)).isFile());
    }

    /**
     * @param name a copy saved before
     * @throws SQLException what H2 throws
     */
    public void putBack(final String name) throws SQLException {
        for (final Map.Entry<String, Connection> each : databases.entrySet()) {
            final File script = new File(script(name, each.getKey()));
            if (!script.isFile()) {
                throw new IllegalArgumentException(String.format(Locale.ROOT, "airgap: no copy named %s was saved",
                        name));
            }
            final ConnectionDatabase database = new ConnectionDatabase(each.getValue());
            database.run(Sql.of("DROP ALL OBJECTS"));
            database.run(Sql.of("RUNSCRIPT FROM {}", Sql.text(script.getAbsolutePath())));
        }
    }

    // The copy's script for one database, named for the database, so a run that lists its databases in another order
    // puts each copy back into the database it was saved from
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
