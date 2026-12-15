package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// A database that answers every query with the same rows, and keeps each statement it is told to run
final class RecordingDatabase implements Database {

    private final List<String[]> answer;
    private final List<String> statements = new ArrayList<>();

    RecordingDatabase(final List<String[]> answer) {
        this.answer = new ArrayList<>(answer);
    }

    static RecordingDatabase empty() {
        return new RecordingDatabase(Collections.<String[]>emptyList());
    }

    @Override
    public List<String[]> rows(final Sql sql, final int columns, final String... parameters) {
        return new ArrayList<>(answer);
    }

    @Override
    public void run(final Sql sql) {
        statements.add(sql.toString());
    }

    List<String> ran() {
        return new ArrayList<>(statements);
    }
}
