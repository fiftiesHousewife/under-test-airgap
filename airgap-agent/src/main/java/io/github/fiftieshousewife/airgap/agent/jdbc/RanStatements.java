package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Json;

// In a test bench run, a line of the SQL record each time a statement runs, {"line":"ran","id":"<its shape's id>",
// "thread":"<the thread it ran on>","caller":"<the project's code running it>","request":true}, request only while
// the thread serves an HTTP request, so the explorer, sending one request at a time, can tell which statements each
// made the application run: the tables each read and wrote, and so which earlier requests a test of it needs sent
// first. The thread separates the request's own statements from background work running at the same time. The caller
// is taken each time, as the shape's line holds only the first code that sent it, and the explorer matches each
// statement to the call in the code that ran it. Never in other runs, where no one reads it and it would only grow
// the record.
final class RanStatements {

    private RanStatements() {
    }

    // The id, once noted: null, for a statement dropped, is passed over
    static String noted(final SqlFile into, final String id) {
        if (id != null && into.isTestBench()) {
            into.append(new Json().field("line", "ran").field("id", id)
                    .field("thread", Thread.currentThread().getName())
                    .field("caller", SqlFrames.caller(into.project, new Throwable().getStackTrace()))
                    .flag("request", ServingThreads.isServing())
                    .toString());
        }
        return id;
    }
}
