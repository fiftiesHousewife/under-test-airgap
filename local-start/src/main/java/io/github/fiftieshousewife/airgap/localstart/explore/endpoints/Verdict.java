package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

/** How a POST endpoint's outcome compares with its approved one: only a loss fails. */
public enum Verdict {
    SAME(true),
    NEW(true),
    GAINED(true),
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
        if (approved.hasSucceeded() != now.hasSucceeded()) {
            return approved.hasSucceeded() ? LOST : GAINED;
        }
        return now.getTable().equals(approved.getTable()) ? SAME : CHANGED;
    }
}
