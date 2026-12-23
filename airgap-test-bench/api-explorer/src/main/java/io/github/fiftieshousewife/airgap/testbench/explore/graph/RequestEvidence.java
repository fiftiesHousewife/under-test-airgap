package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.ComparisonRecords;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.GraphRun;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.RowsFound;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.RecordedQuery;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.GraphSolve;
import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.testbench.explore.record.Ran;
import io.github.fiftieshousewife.airgap.testbench.explore.record.RecordReader;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

// What the agent recorded of the last request sent, laid on the handler's graph: the side it took of each gate, from
// its comparisons, and the rows its repository calls found, from the queries the SQL record gained while it ran, run
// again on the stand-in database. As the run starts, the statements the SQL record holds are kept, line by line, so a
// query of the request names a statement an earlier request ran first. Its other threads' statements are read too,
// each query matched to a repository call by the code that ran it
final class RequestEvidence {

    private final GraphSolve solve;
    private final ComparisonRecords records;
    private final GrowingFile sql;
    private final Connection database;
    private final RecordReader reader = new RecordReader();
    private Function<Passed, Optional<Boolean>> sides = ignoredSide -> Optional.empty();
    private RowsFound rows = RowsFound.NONE_RECORDED;

    // The record is the SQL record, beside the agent's report and the comparisons
    RequestEvidence(final GraphSolve solve, final File record, final Connection database) throws IOException {
        this.solve = solve;
        this.records = new ComparisonRecords(record.getAbsoluteFile().getParentFile());
        this.sql = new GrowingFile(record);
        this.database = database;
        sql.eachGained(reader::readStatement);
    }

    ComparisonRecords comparisons() {
        return records;
    }

    // Reads what the agent recorded of the request sent with the id, waiting for its comparisons to be written
    void read(final String id) throws IOException {
        sides = solve.sides(records.of(id));
        rows = solve.rows(queries(reader.read(sql.gained())), database);
    }

    // A run over the graph for the body, each gate the judge leaves undecided taken as the request took it
    GraphRun.GraphRunBuilder run(final Map<String, Object> body) {
        return solve.run(body).rowsFound(rows).sidesTaken(sides);
    }

    private static List<RecordedQuery> queries(final List<RecordReader.Recorded> recorded) {
        return recorded.stream()
                .filter(Ran.class::isInstance)
                .map(Ran.class::cast)
                .map(RequestEvidence::query)
                .collect(Collectors.toList());
    }

    static RecordedQuery query(final Ran ran) {
        final int most = ran.getBound().stream().mapToInt(v -> v.getPosition()).max().orElse(0);
        final List<String> values = new ArrayList<>(Collections.nCopies(most, (String) null));
        ran.getBound().forEach(v -> values.set(v.getPosition() - 1, v.getText()));
        return new RecordedQuery(ran.getCaller(), ran.getSql(), values);
    }
}
