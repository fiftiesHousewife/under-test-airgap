package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import lombok.Value;

// One body sent: the id the agent keeps its records by, its status and response, the exception it met where the
// agent kept one, and how many comparisons the agent kept for it, a measure of how far through the code it went
@Value
class GraphSent {

    String id;
    int status;
    String response;
    Fault fault;
    int compared;

    boolean isSuccess() {
        return status / 100 == 2;
    }

    // Whether it got further than the request given: a 2xx; a throw the stacks show came later in the code, from a
    // later line of the method they part in, as the same check reached for the next list is; where they don't, a throw
    // at the same frame whose response lists fewer problems, as where the code collects its errors and throws them
    // together, or one at another frame after more comparisons. More comparisons at the same frame mean nothing, as
    // the count varies a little between requests alike. A server error where the other was rejected is further only
    // where the stacks show it came later: one at another place may be the edit breaking the body's shape
    boolean isFurtherThan(final GraphSent earlier) {
        if (isSuccess()) {
            return true;
        }
        if (!bothThrew(earlier)) {
            return false;
        }
        final int order = ThrowOrder.compare(fault.getFrames(), earlier.fault.getFrames());
        return order == 0 && !isServerErrorAfterRejected(earlier) ? isFurtherUnordered(earlier) : order > 0;
    }

    private boolean isFurtherUnordered(final GraphSent earlier) {
        return thrownAt().equals(earlier.thrownAt())
                ? ListedProblems.in(response) < ListedProblems.in(earlier.response)
                : compared > earlier.compared;
    }

    // Whether the request threw where the earlier one did, listing problems, but not the same ones: an edit that moved
    // a problem to another field, as leaving out one of two fields that must be sent together does
    boolean isSidewaysFrom(final GraphSent earlier) {
        return threwWhere(earlier) && ListedProblems.in(response) > 0
                && !ListedProblems.listed(response).equals(ListedProblems.listed(earlier.response));
    }

    // Whether both threw at the same frame, neither a server error where the other was rejected
    private boolean threwWhere(final GraphSent earlier) {
        return bothThrew(earlier) && !isServerErrorAfterRejected(earlier) && thrownAt().equals(earlier.thrownAt());
    }

    private boolean bothThrew(final GraphSent earlier) {
        return fault != null && earlier.fault != null;
    }

    private boolean isServerErrorAfterRejected(final GraphSent earlier) {
        return status / 100 == 5 && earlier.status / 100 == 4;
    }

    // The frame the request's exception was thrown at, as a.b.C.method:12; empty where the agent kept none
    String thrownAt() {
        return fault == null ? "" : fault.getAt();
    }
}
