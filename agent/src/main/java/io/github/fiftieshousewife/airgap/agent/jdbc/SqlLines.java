package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.dialects.calls.CallText;
import io.github.fiftieshousewife.airgap.dialects.lexing.Shape;

// The lines of the SQL record that name the code that sent a statement: a statement's shape, and a statement dropped.
// Each holds the dialect it was sent in and where it came from: the library nearest the driver (via), and the project's
// code that sent it (caller).
final class SqlLines {

    private final String dialect;
    private final String via;
    private final String caller;

    SqlLines(final String dialect, final String via, final String caller) {
        this.dialect = dialect;
        this.via = via;
        this.caller = caller;
    }

    // how is the method it was sent by, and run the kind of JVM
    // A call to a stored procedure also names the procedure, whether it is a function's, and each argument's parameter
    Json statement(final Shape shape, final String how, final String run) {
        final Json line = new Json().field("line", "statement").field("id", shape.getId()).field("sql", shape.getText())
                .field("dialect", dialect).field("how", how).array("placeholders", shape.getPlaceholders())
                .field("via", via).field("caller", caller).field("run", run);
        final CallText call = CallText.of(shape.getText());
        return call == null ? line : line.field("procedure", call.getProcedure()).flag("function", call.isReturning())
                .array("argument_names", call.getArgumentNames());
    }

    Json dropped(final String why) {
        return new Json().field("line", "dropped").field("why", why).field("dialect", dialect)
                .field("via", via).field("caller", caller);
    }
}
