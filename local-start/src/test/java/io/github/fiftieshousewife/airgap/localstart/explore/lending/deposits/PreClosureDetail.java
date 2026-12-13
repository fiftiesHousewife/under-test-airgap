package io.github.fiftieshousewife.airgap.localstart.explore.lending.deposits;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

// A deposit product's pre-closure rules, kept in columns of its terms' table
@Embeddable
public class PreClosureDetail {

    @Column(name = "pre_closure_penal_applicable")
    private final Boolean penalApplicable;

    @Column(name = "pre_closure_penal_interest")
    private final Number penalInterest;

    PreClosureDetail(final Boolean penalApplicable, final Number penalInterest) {
        this.penalApplicable = penalApplicable;
        this.penalInterest = penalInterest;
    }

    public boolean isPenalApplicable() {
        return Boolean.TRUE.equals(penalApplicable);
    }

    public Number getPenalInterest() {
        return penalInterest;
    }
}
