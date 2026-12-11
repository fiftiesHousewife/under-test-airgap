package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.StandInDatabase;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.TableLevels;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * An API document's creates, run as a work list (see {@link CreateWorkList}) against the application under local
 * start. Rows are found and made with SQL in the stand-in database with the most tables, over its H2 server; each
 * try's SQL is read from the lines the record gained while it ran. The salt, a value of the run's own, makes the
 * markers sent where the database already holds a field's usual marker.
 */
@Builder
public final class CreatesRun {

    private final List<Operation> creates;
    private final File record;
    private final Sender sender;
    private final LocalDate today;
    private final String salt;

    /** Sends a request to the application. */
    public interface Sender {

        /**
         * @param request a try, as the API document's operation sends it
         * @return its status and the text of its response and of the exceptions its request met
         * @throws IOException if it couldn't be sent
         */
        TrySent send(Sent request) throws IOException;
    }

    /**
     * @return how each create ended, by its route
     * @throws IOException if the record or the servers' file can't be read
     * @throws SQLException if the stand-in database can't be read
     */
    public Map<String, Next> run() throws IOException, SQLException {
        try (Connection connection = largest(StandInDatabases.beside(record))) {
            final Catalog catalog = Catalog.read(connection);
            final ConditionRows rows = new ConditionRows(connection, catalog, today);
            final TryReading reading = new TryReading(catalog.tables());
            final GrowingFile lines = new GrowingFile(record);
            reading.readBefore(lines.gained());
            final FirstBodies firsts = new FirstBodies(new UniqueValueMarkers(), today, salt);
            final OperationCreates made = OperationCreates.builder().firsts(firsts).rows(lookup -> found(rows, lookup))
                    .reading(reading).sender(sender).record(lines)
                    .faults(new ServerFaults(record.getParentFile())).examples(new DocumentExamples(creates.stream()
                            .map(Operation::fields).collect(Collectors.toList()))).build();
            return new CreateWorkList(TableLevels.of(catalog.names(), catalog.foreignKeys())::levelOf,
                    lookup -> madeWithSql(rows, lookup)).run(creates.stream()
                    .map(made::of).collect(Collectors.toList()));
        }
    }

    // A connection to the database with the most tables, the others closed
    private static Connection largest(final List<StandInDatabase> databases) throws SQLException {
        Connection largest = null;
        int most = -1;
        for (final StandInDatabase database : databases) {
            final Connection connection = database.connect();
            final int tables = Catalog.read(connection).names().size();
            if (tables > most) {
                closeQuietly(largest);
                largest = connection;
                most = tables;
            } else {
                connection.close();
            }
        }
        if (largest == null) {
            throw new SQLException("No stand-in database is served beside the record");
        }
        return largest;
    }

    private static void closeQuietly(final Connection connection) throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }

    private static Optional<String> found(final ConditionRows rows, final Lookup lookup) {
        try {
            return lookup.getConditions() == null ? Optional.empty()
                    : rows.find(lookup.getConditions(), lookup.getColumn());
        } catch (SQLException unread) {
            return Optional.empty();
        }
    }

    private static Optional<String> madeWithSql(final ConditionRows rows, final Lookup lookup) {
        try {
            rows.make(lookup.getConditions(), lookup.getColumn());
            return Optional.empty();
        } catch (SQLException refused) {
            return Optional.of(refused.getMessage());
        }
    }
}
