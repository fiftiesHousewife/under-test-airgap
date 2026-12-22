package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Map;
import lombok.Value;

// The method a run's condition is put into the terms of next, and the parameters of the method inside it in its terms
@Value
class Frame {
    MethodRef caller;
    Map<Integer, Term> actuals;
}
