package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

/**
 * How a POST endpoint's outcome compares with its approved one: only a loss fails. Succeeding from a later stage
 * than approved is a loss, from an earlier one a gain. An endpoint is run from each stage in turn until it succeeds,
 * so a stop from a stage below the one it was approved to succeed from is waiting, and passes.
 */
public enum Verdict {
    SAME(true),
    NEW(true),
    GAINED(true),
    WAITING(true),
    LOST(false),
    CHANGED(false);

    private final boolean passing;

    Verdict(final boolean passing) {
        this.passing = passing;
    }

    /** @return whether the endpoint's test passes */
    public boolean passes() {
        return passing;
    }

    static Verdict of(final EndpointOutcome approved, final EndpointOutcome now) {
        return approved == null ? NEW : against(approved, now);
    }

    private static Verdict against(final EndpointOutcome approved, final EndpointOutcome now) {
        if (approved.hasSucceeded()) {
            return now.hasSucceeded() ? bothSucceeded(approved, now) : stopped(approved, now);
        }
        return now.hasSucceeded() ? GAINED : SAME;
    }

    private static Verdict stopped(final EndpointOutcome approved, final EndpointOutcome now) {
        return approved.getStage() > now.getStage() ? WAITING : LOST;
    }

    private static Verdict bothSucceeded(final EndpointOutcome approved, final EndpointOutcome now) {
        if (now.getStage() != approved.getStage()) {
            return now.getStage() < approved.getStage() ? GAINED : LOST;
        }
        return now.getTable().equals(approved.getTable()) ? SAME : CHANGED;
    }
}
