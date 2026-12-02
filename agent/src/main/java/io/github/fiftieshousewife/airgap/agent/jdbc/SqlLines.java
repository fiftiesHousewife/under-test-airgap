package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.dialects.lexing.Shape;

// The lines of the SQL record that name the code that sent a statement: a statement's shape, and a statement dropped.
// Each is given where it came from: the library nearest the driver, and the project's code that sent it.
final class SqlLines {

    private SqlLines() {
    }

    // sent is the dialect, the method it was sent by, and the kind of JVM
    static Json statement(final Shape shape, final String[] sent, final String[] origin) {
        return new Json().field("line", "statement").field("id", shape.getId()).field("sql", shape.getText())
                .field("dialect", sent[0]).field("how", sent[1]).array("placeholders", shape.getPlaceholders())
                .field("via", origin[0]).field("caller", origin[1]).field("run", sent[2]);
    }

    static Json dropped(final String why, final String dialect, final String[] origin) {
        return new Json().field("line", "dropped").field("why", why).field("dialect", dialect)
                .field("via", origin[0]).field("caller", origin[1]);
    }
}
