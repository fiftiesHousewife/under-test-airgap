package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import lombok.Value;

// One body sent: the id the agent keeps its records by, its status and response, and the exception it met where the
// agent kept one
@Value
class GraphSent {

    String id;
    int status;
    String response;
    Fault fault;

    boolean isSuccess() {
        return status / 100 == 2;
    }

    // Whether it got past the throw given, a.b.C.method:12: a 2xx, or a throw the agent kept elsewhere
    boolean passes(final String thrown) {
        return isSuccess() || fault != null && !thrown.equals(fault.getAt());
    }

    // The frame the request's exception was thrown at, as a.b.C.method:12; empty where the agent kept none
    String thrownAt() {
        return fault == null ? "" : fault.getAt();
    }
}
