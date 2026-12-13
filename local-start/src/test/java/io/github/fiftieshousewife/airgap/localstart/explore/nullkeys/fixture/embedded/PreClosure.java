package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.embedded;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Transient;

// The embedded object: one column named by its annotation, one by its field, and a field that is no column
@Embeddable
public class PreClosure {

    @Column(name = "pre_closure_penal_applicable")
    private Boolean penalApplicable;

    private Integer penalType;

    @Transient
    private String shown;

    public PreClosure(final Boolean penalApplicable, final Integer penalType, final String shown) {
        this.penalApplicable = penalApplicable;
        this.penalType = penalType;
        this.shown = shown;
    }

    public boolean isPenalApplicable() {
        return penalApplicable;
    }

    public Integer getPenalType() {
        return penalType;
    }

    public String getShown() {
        return shown;
    }
}
