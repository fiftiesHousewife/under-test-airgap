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
import java.util.regex.Pattern;

/**
 * Named copies of every stand-in database, such as a stage's starting rows, saved through the explorer's own
 * connection to each database's server and put back before a POST endpoint runs. A copy is a script of the whole
 * database, from H2's {@code SCRIPT}. Putting it back drops everything in the database and runs the script, so rows,
 * keys, sequences and any change to the schema all go back to the copy.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "A copy's name is a plain name, checked before use")
public final class SavedCopies implements AutoCloseable {

    private static final Pattern PLAIN_NAME = Pattern.compile("[a-z0-9-]+");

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
        final Map<String, Connection> databases = new LinkedHashMap<>();
        for (final StandInDatabase standIn : standIns) {
            databases.put(standIn.getDatabase(), standIn.connect());
        }
        return new SavedCopies(databases, folder);
    }

    /**
     * @param name the copy's name, such as a stage's; a copy saved before under the name is replaced
     * @throws SQLException what H2 throws
     */
    public void save(final String name) throws SQLException {
        int at = 0;
        for (final Connection connection : databases.values()) {
            new ConnectionDatabase(connection).run(Sql.of("SCRIPT TO {}", Sql.text(script(name, at++))));
        }
    }

    /** @param name a copy's name @return whether a copy of every database was saved under it, in this run or before */
    public boolean isSaved(final String name) {
        for (int at = 0; at < databases.size(); at++) {
            if (!new File(script(name, at)).isFile()) {
                return false;
            }
        }
        return true;
    }

    /**
     * @param name a copy saved before
     * @throws SQLException what H2 throws
     */
    public void putBack(final String name) throws SQLException {
        int at = 0;
        for (final Connection connection : databases.values()) {
            final File script = new File(script(name, at++));
            if (!script.isFile()) {
                throw new IllegalArgumentException(String.format(Locale.ROOT, "airgap: no copy named %s was saved",
                        name));
            }
            final ConnectionDatabase database = new ConnectionDatabase(connection);
            database.run(Sql.of("DROP ALL OBJECTS"));
            database.run(Sql.of("RUNSCRIPT FROM {}", Sql.text(script.getAbsolutePath())));
        }
    }

    private String script(final String name, final int database) {
        if (!PLAIN_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException(String.format(Locale.ROOT,
                    "airgap: a copy's name holds only small letters, digits and hyphens, not %s", name));
        }
        return new File(folder, String.format(Locale.ROOT, "%s-%d.sql", name, database)).getAbsolutePath();
    }

    @Override
    public void close() throws SQLException {
        for (final Connection connection : databases.values()) {
            connection.close();
        }
    }
}
