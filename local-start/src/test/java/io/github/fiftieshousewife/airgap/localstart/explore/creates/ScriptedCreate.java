package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// A create that follows its script: each lookup it needs handed to the rows, until it ends. One the rows don't give a
// row for stays at that step, so the create asks again when it runs again
final class ScriptedCreate implements CreateRun {

    private final String route;
    private final String table;
    private final Next[] script;
    private List<String> runs = new ArrayList<>();
    private int at;

    ScriptedCreate(final String name, final String table, final Next... script) {
        this.route = name;
        this.table = table;
        this.script = script.clone();
    }

    // A step asking for a row of the table, by its id
    static Next needing(final String table) {
        return needing(table, "1");
    }

    static Next needing(final String table, final String value) {
        return Next.needsRow(Lookup.builder().table(table).column("id").value(value).referred(true).build());
    }

    // The list each run adds the create's name to
    ScriptedCreate recordingIn(final List<String> list) {
        this.runs = list;
        return this;
    }

    @Override
    public String name() {
        return route;
    }

    @Override
    public String reached() {
        return table;
    }

    @Override
    public Next run(final RowMaker rows) {
        runs.add(route);
        for (; at < script.length; at++) {
            if (script[at].getStep() != Next.Step.NEEDS_ROW) {
                return script[at];
            }
            final Optional<Next> end = rows.make(script[at].getNeeded());
            if (end.isPresent()) {
                return end.get();
            }
        }
        return Next.stopped("the script ended");
    }
}
