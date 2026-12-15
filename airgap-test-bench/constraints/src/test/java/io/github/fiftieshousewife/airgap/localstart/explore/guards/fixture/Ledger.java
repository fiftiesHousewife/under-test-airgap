package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

// An entity whose check fails to run on a level of 0, dividing by it
@SuppressFBWarnings(value = {"UWF_UNWRITTEN_FIELD", "NP_UNWRITTEN_FIELD"},
        justification = "Its fields are set as a persistence provider sets them, from a row")
public class Ledger {

    private Integer level;

    public boolean isOpen() {
        return 10 / level == 5;
    }
}
