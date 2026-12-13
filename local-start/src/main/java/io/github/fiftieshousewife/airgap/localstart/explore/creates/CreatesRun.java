package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.classpath.ProgramCommand;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TryReading;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.states.EmbeddedStates;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.states.GuardStates;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.FirstBodies;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.entities.EnumColumns;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.declared.BodyConstraints;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.GuardReader;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.PassingValuesProgram;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.SeparateJvmPassingValues;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.NullEmbedded;
import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.Fillers;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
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
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * An API document's creates, surveyed and then run in the order of their tables (see {@link CreatesInOrder}) against
 * the application under local start. Rows are found and made with SQL in the stand-in database with the most tables,
 * over its H2 server; each try's SQL is read from the lines the record gained while it ran. The salt, a value of the
 * run's own, makes the markers sent where the database already holds a field's usual marker. Given the application's
 * start command, a try that failed on a check of a row's state has the row put in the state that passes it (see {@link
 * GuardStates}), the application's code that checks it run in a JVM started as the application is, under its agent,
 * and a row whose embedded object the code found null has its columns filled (see {@link EmbeddedStates}).
 * Given the name of the user its requests are logged in as, a lookup of that user that finds no row has one made.
 */
@Builder
public final class CreatesRun {

    private final List<Operation> creates;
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
         * @param route the create's route, as the API document's operation names it: {@code POST /clients}
         * @param body the values of the try's fields, by their paths
         * @param request the try, as the API document's operation sends it, with its id
         * @return its status and the text of its response and of the exceptions its request met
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
            final ConditionRows rows = rowsIn(connection, catalog).notingIn(sorted.madeWithSql());
            final TryReading reading = new TryReading(catalog.tables()).loggedInAs(user);
            final GrowingFile lines = new GrowingFile(record);
            reading.readBefore(lines.gained());
            final FirstBodies firsts = new FirstBodies(new UniqueValueMarkers(), today, salt);
            final OperationCreates made = OperationCreates.builder().firsts(firsts).rows(lookup -> found(rows, lookup))
                    .reading(reading).sender(sender).record(lines).paths(paths).faults(sorted)
                    .examples(new DocumentExamples(creates.stream().map(Operation::fields)
                            .collect(Collectors.toList())))
                    .states(states(rows)).nullKeys(new FaultNullKeys(classPath()))
                    .codeChecks(new FaultChecks(classPath())).codeValues(new FaultCodeValues(classPath()))
                    .declared(new BodyConstraints(new ClassPathFiles(classPath()))::of).build();
            return new CreatesInOrder(lookup -> madeWithSql(rows, lookup), TableLevels.anyCase(catalog))
                    .run(creates.stream().map(made::of).collect(Collectors.toList()));
        }
    }

    private List<File> classPath() {
        return ProgramCommand.classPath(start);
    }

    // Each row put in the state a check in the application's code needs, when the application's start is given: its
    // class files read from its class path, and the values put to the check in a JVM started as it is; and a row
    // whose embedded object the code found null, read from the same class files
    private Predicate<TryOutcome> states(final ConditionRows rows) {
        final File folder = record.getAbsoluteFile().getParentFile();
        final List<String> program = ProgramCommand.of(start, new File(folder, "passing-values-calls.jsonl"),
                PassingValuesProgram.class.getName());
        final ClassPathFiles classes = new ClassPathFiles(classPath());
        final Predicate<TryOutcome> guards = program.isEmpty() ? ignored -> false : GuardStates.builder()
                .reader(new GuardReader(classes)).values(new SeparateJvmPassingValues(program, folder)).rows(rows)
                .build();
        return guards.or(new EmbeddedStates(new NullEmbedded(new ClassFiles(classes)), rows));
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
