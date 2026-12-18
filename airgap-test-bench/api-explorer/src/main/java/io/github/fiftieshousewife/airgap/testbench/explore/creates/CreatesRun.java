package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.testbench.classpath.ProgramCommand;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.faults.FaultChecks;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.ComparedFirst;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.ComparisonRecords;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.EnteredRecords;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.faults.FaultCodeValues;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.faults.FaultNullKeys;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TryReading;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.ActionStates;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.ActionValues;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.CodeStates;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.MadeRows;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.RowActions;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.states.SentActions;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.FirstBodies;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.BodyConstraints;
import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.testbench.explore.entities.EnumColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.plan.FrameRules;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.ConditionRows;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.Fillers;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.RowKeys;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SourcesLog;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.TableLevels;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * An API document's creates, surveyed and then run in the order of their tables (see {@link CreatesInOrder}) against
 * the application on the test bench. Rows are found and made with SQL in the stand-in database with the most tables,
 * over its H2 server; each try's SQL is read from the lines the record gained while it ran. The salt, the run's own,
 * makes the markers sent where the database holds a field's usual one. A row a try read or a lookup needs is put in
 * the state it needs through the document's actions on it (see {@link ActionStates}), else with SQL (see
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
    @Builder.Default private final BooleanSupplier endsTheSurvey = () -> false;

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
            final ConditionRows rows = rowsIn(connection, catalog).notingIn(faults.madeWithSql()::note, record);
            final GrowingFile lines = new GrowingFile(record);
            final SourcesLog log = new SourcesLog(record.getAbsoluteFile().getParentFile());
            final OperationCreates tried = tried(catalog, rows, lines).toBuilder().sources(log).build();
            final ActionStates actions = actions(new RowKeys(connection, catalog), lines, tried);
            final OperationCreates made = tried.toBuilder().states(actions.or(CodeStates.of(start, record, rows)))
                    .build();
            final CreatesInOrder order = new CreatesInOrder(lookup -> SqlRows.logged(rows, lookup, log),
                    TableLevels.anyCase(catalog));
            log.askedBy(order::asking);
            return order.withActionsFirst(lookup -> actions.meeting(lookup, asked -> SqlRows.found(rows, asked)))
                    .endingAtTheSurvey(endsTheSurvey)
                    .run(creates.stream().map(made::of).collect(Collectors.toList()));
        }
    }

    // Each create's tries, before the walk through the actions that puts a row in the state a try needs
    private OperationCreates tried(final Catalog catalog, final ConditionRows rows, final GrowingFile lines)
            throws IOException {
        final ClassPathFiles files = new ClassPathFiles(classPath());
        return OperationCreates.builder().rows(lookup -> SqlRows.found(rows, lookup))
                .firsts(new FirstBodies(new UniqueValueMarkers(), today, salt)).made(madeRows)
                .reading(readingOf(catalog, lines)).sender(sender).record(lines).paths(paths).faults(faults)
                .examples(new DocumentExamples(Stream.concat(creates.stream(), others.stream()).distinct()
                        .map(Operation::fields).collect(Collectors.toList())))
                .nullKeys(new FaultNullKeys(classPath())).codeChecks(new FaultChecks(classPath()))
                .codeValues(FrameRules.after(new ComparedFirst(FaultCodeValues.of(classPath(), record), faults,
                        new ComparisonRecords(record.getParentFile())),
                        new FrameRules(new ClassFiles(files), new EnteredRecords(record.getParentFile())
                                .ofEach(faults::lastId))))
                .declared(new BodyConstraints(files)).build();
    }

    private List<File> classPath() {
        return ProgramCommand.classPath(start);
    }

    private TryReading readingOf(final Catalog catalog, final GrowingFile lines) throws IOException {
        final TryReading reading = new TryReading(catalog.tables()).loggedInAs(user);
        lines.eachGained(reading::readBefore);
        return reading;
    }

    // The actions on the rows a failed try read, each body made by the creates' tries (see OperationCreates#acted)
    private ActionStates actions(final RowKeys keys, final GrowingFile lines, final OperationCreates tried) {
        final List<Operation> all = Stream.concat(creates.stream(), others.stream()).collect(Collectors.toList());
        final SentActions send = new SentActions(sender::send, faults, lines);
        return ActionStates.builder().actions(RowActions.of(all, ActionValues.builder().send(send)
                .faults(faults).values(new FaultCodeValues(classPath())).build())).rows(keys).act(tried::acted)
                .passOver(send::passOver).made(madeRows).build();
    }

    private ConditionRows rowsIn(final Connection connection, final Catalog catalog) {
        return new ConditionRows(connection, catalog, new Fillers(today, new EnumColumns(classPath())));
    }
}
