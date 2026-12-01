package io.github.fiftieshousewife.airgap.agent;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// The calls a test's deciders record, and what the report's schema finds wrong with their lines.
public final class RecordedCalls {

    private final List<Call> recorded = new ArrayList<>();

    public Decider decider(final String settings) {
        return new Decider(Settings.parse(settings), recorded::add);
    }

    public List<Call> calls() {
        return Collections.unmodifiableList(recorded);
    }

    public List<String> schemaProblems() throws IOException {
        final ReportSchema schema = new ReportSchema();
        final List<String> problems = new ArrayList<>();
        recorded.forEach(call -> schema.problems(call.toJson()).forEach(problem -> problems.add(problem.toString())));
        return problems;
    }
}
