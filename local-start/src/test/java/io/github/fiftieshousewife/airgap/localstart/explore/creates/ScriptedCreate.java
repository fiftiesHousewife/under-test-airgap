package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import java.util.ArrayList;
import java.util.List;

// A create that follows its script: each lookup it needs handed to the rows, until it ends. One the rows end stays at
// that step, so the create asks again when it runs again. A step after a row made with SQL that asks by that row's id
// stands for a lookup the row didn't meet
final class ScriptedCreate implements CreateRun {

    private final String route;
    private final String table;
    private final Next[] script;
    private List<String> runs = new ArrayList<>();
    private boolean madeFirst;
    private boolean made;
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

    // Its table known only once it made a row, as a create that looks up a row before its INSERT runs is
    ScriptedCreate knownOnceMade() {
        madeFirst = true;
        return this;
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
        return madeFirst && !made ? "" : table;
    }

    @Override
    public Next run(final RowMaker rows) {
        runs.add(route);
        for (; at < script.length; at++) {
            if (script[at].getStep() != Next.Step.NEEDS_ROW) {
                made = script[at].isMade();
                return script[at];
            }
            final GivenRow given = rows.make(script[at].getNeeded());
            if (given.getEnd() != null) {
                return given.getEnd();
            }
        }
        return Next.stopped("the script ended");
    }
}
