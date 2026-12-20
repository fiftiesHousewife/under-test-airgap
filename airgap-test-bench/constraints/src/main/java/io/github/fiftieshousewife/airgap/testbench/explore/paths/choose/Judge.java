package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.ChainRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdicts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.util.Collections;

// What every body tried is judged with: the rows the chain made and the application's methods run; and the kind
// each field may be sent as (see FieldKinds), none until the paths and the example are known
final class Judge {

    private final ChainRows rows;
    private final MethodRuns runs;
    private FieldKinds kinds = FieldKinds.of(Collections.emptyList(), Collections.emptyMap());

    Judge(final ChainRows rows, final MethodRuns runs) {
        this.rows = rows;
        this.runs = runs;
    }

    void knowing(final FieldKinds known) {
        this.kinds = known;
    }

    FieldKinds getKinds() {
        return kinds;
    }

    Verdicts of(final Object body) {
        return new Verdicts(body, rows, runs);
    }

    ChainRows getRows() {
        return rows;
    }
}
