package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Json;

// In a local start, a line of the SQL record each time a statement runs, {"line":"ran","id":"<its shape's id>"}, so
// the explorer, sending one request at a time, can tell which statements each made the application run: the tables
// each read and wrote, and so which earlier requests a test of it needs sent first. Never in other runs, where no one
// reads it and it would only grow the record.
final class RanStatements {

    private RanStatements() {
    }

    // The id, once noted: null, for a statement dropped, is passed over
    static String noted(final SqlFile into, final String id) {
        if (id != null && into.isLocalStart()) {
            into.append(new Json().field("line", "ran").field("id", id).toString());
        }
        return id;
    }
}
