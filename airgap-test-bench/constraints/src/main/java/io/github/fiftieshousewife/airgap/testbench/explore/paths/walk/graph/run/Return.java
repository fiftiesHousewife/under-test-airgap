package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import lombok.Value;

// Where a run goes back to once a call returns: the method, its call and the frames it had there
@Value
class Return {
    MethodRef caller;
    Node call;
    Link<Frame> frames;
}
