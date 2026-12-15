package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.classpath.ProgramCommand;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.faults.FaultChecks;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.faults.FaultCodeValues;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.faults.FaultNullKeys;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TryReading;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.states.CodeStates;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.states.CommandStates;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.states.MadeRows;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.states.RowCommands;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.states.SentCommands;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.FirstBodies;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.declared.BodyConstraints;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.entities.EnumColumns;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.Fillers;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowKeys;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.TableLevels;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * An API document's creates, surveyed and then run in the order of their tables (see {@link CreatesInOrder}) against
 * the application under local start. Rows are found and made with SQL in the stand-in database with the most tables,
 * over its H2 server; each try's SQL is read from the lines the record gained while it ran. The salt, the run's own,
 * makes the markers sent where the database holds a field's usual one. A row a try read or a lookup needs is put in
 * the state it needs through the document's commands on it (see {@link CommandStates}), else with SQL (see
 * {@link CodeStates}). A lookup of the user the requests are logged in as that finds no row has one made.
 */
@Builder
public final class CreatesRun {

    private final List<Operation> creates;
    @Builder.Default private final List<Operation> others = Collections.emptyList();
    @Builder.Default private final MadeRows madeRows = new MadeRows();
    private final File record;
    private final Sender sender;
    private final LocalDate today;
    private final String salt;
    @Builder.Default private final List<String> start = Collections.emptyList();
    private final ServerFaults faults;
    private final String user;
    @Builder.Default private final Function<String, Map<String, String>> paths = ignored -> Collections.emptyMap();

    /** Sends a request to the application. */
    public interface Sender {
        /**
         * @param route the create's route, as the document's operation names it: {@code POST /clients}
         * @param body the values of the try's fields, by their paths
         * @param request the try, as the API document's operation sends it, with its id
         * @return its status, and the text of its response and of the exceptions its request met
         * @throws IOException if it couldn't be sent
         */
        TrySent send(String route, Map<String, String> body, Sent request) throws IOException;
    }

    /**
     * @return how each create ended, by its route
     * @throws IOException if the record or the servers' file can't be read
     * @throws SQLException if the stand-in database can't be read
     */
    public Map<String, Next> run() throws IOException, SQLException {
        try (Connection connection = StandInDatabases.largest(StandInDatabases.beside(record))) {
            final Catalog catalog = Catalog.read(connection);
            final ServerFaults sorted = faults == null ? new ServerFaults(record.getParentFile()) : faults;
            final ConditionRows rows = rowsIn(connection, catalog).notingIn(sorted.madeWithSql(), record);
            final GrowingFile lines = new GrowingFile(record);
            final CommandStates commands = commands(new RowKeys(connection, catalog), sorted, lines);
            final OperationCreates made = OperationCreates.builder().rows(lookup -> found(rows, lookup))
                    .firsts(new FirstBodies(new UniqueValueMarkers(), today, salt)).made(madeRows)
                    .reading(readingOf(catalog, lines)).sender(sender).record(lines).paths(paths).faults(sorted)
                    .examples(new DocumentExamples(creates.stream().map(Operation::fields)
                            .collect(Collectors.toList())))
                    .states(commands.or(CodeStates.of(start, record, rows))).nullKeys(new FaultNullKeys(classPath()))
                    .codeChecks(new FaultChecks(classPath())).codeValues(FaultCodeValues.of(classPath(), record))
                    .declared(new BodyConstraints(new ClassPathFiles(classPath()))).build();
            return new CreatesInOrder(lookup -> madeWithSql(rows, lookup), TableLevels.anyCase(catalog))
                    .commanding(lookup -> commands.meeting(lookup, asked -> found(rows, asked))).run(creates.stream()
                    .map(made::of).collect(Collectors.toList()));
        }
    }

    private List<File> classPath() {
        return ProgramCommand.classPath(start);
    }

    private TryReading readingOf(final Catalog catalog, final GrowingFile lines) throws IOException {
        final TryReading reading = new TryReading(catalog.tables()).loggedInAs(user);
        reading.readBefore(lines.gained());
        return reading;
    }

    // The commands on the rows a failed try read, through the application's API, the stand-in read for their keys
    private CommandStates commands(final RowKeys keys, final ServerFaults sorted, final GrowingFile lines) {
        final List<Operation> all = Stream.concat(creates.stream(), others.stream()).collect(Collectors.toList());
        final SentCommands send = new SentCommands(sender::send, sorted, lines);
        return CommandStates.builder().commands(RowCommands.of(all, CommandValues.builder().send(send)
                .faults(sorted).values(new FaultCodeValues(classPath())).build())).rows(keys).send(send)
                .passOver(send::passOver).made(madeRows).build();
    }

    // The id of a row that meets the lookup, if one does; a query that fails isn't read as no row
    static Optional<String> found(final ConditionRows rows, final Lookup lookup) {
        try {
            return lookup.getConditions() == null ? Optional.empty()
                    : rows.find(lookup.getConditions(), lookup.getColumn());
        } catch (SQLException unread) {
            throw new RowsUnread(unread);
        }
    }

    // A row made for the lookup's conditions, with a key the database generates, for the field that asked alone
    private static GivenRow madeWithSql(final ConditionRows rows, final Lookup lookup) {
        try {
            return GivenRow.made(rows.make(lookup.getConditions() == null
                    ? RowConditions.builder().table(lookup.getTable()).lookedUpBy(lookup.getColumn()).build()
                    : lookup.getConditions(), lookup.getColumn()));
        } catch (SQLException rejected) {
            return GivenRow.ended(Next.stopped(rejected.getMessage()));
        }
    }

    private ConditionRows rowsIn(final Connection connection, final Catalog catalog) {
        return new ConditionRows(connection, catalog, new Fillers(today, new EnumColumns(classPath())));
    }
}
