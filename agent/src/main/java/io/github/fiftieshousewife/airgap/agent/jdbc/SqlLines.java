package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.dialects.lexing.Shape;
import java.util.List;

// The lines of the SQL record that name the code that sent a statement: a statement's shape, and a statement dropped
final class SqlLines {

    private SqlLines() {
    }

    // sent is the dialect, the method it was sent by, and the kind of JVM
    static Json statement(final Shape shape, final String[] sent, final List<String> project,
            final StackTraceElement[] frames) {
        return new Json().field("line", "statement").field("id", shape.getId()).field("sql", shape.getText())
                .field("dialect", sent[0]).field("how", sent[1]).array("placeholders", shape.getPlaceholders())
                .field("via", SqlFrames.via(frames)).field("caller", SqlFrames.caller(project, frames))
                .field("run", sent[2]);
    }

    static Json dropped(final String why, final String dialect, final List<String> project,
            final StackTraceElement[] frames) {
        return new Json().field("line", "dropped").field("why", why).field("dialect", dialect)
                .field("via", SqlFrames.via(frames)).field("caller", SqlFrames.caller(project, frames));
    }
}
