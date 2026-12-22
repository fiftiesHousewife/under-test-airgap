package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import java.util.OptionalInt;

/**
 * The rows the statements a call on an application's repository ran found, as a request's recorded SQL shows them;
 * where none are recorded, each call is taken to find nothing.
 */
@FunctionalInterface
public interface RowsFound {

    RowsFound NONE_RECORDED = ignoredCall -> OptionalInt.empty();

    /** @return how many rows its statements found, or empty where no statement a request ran is matched to it */
    OptionalInt of(CallTo call);
}
