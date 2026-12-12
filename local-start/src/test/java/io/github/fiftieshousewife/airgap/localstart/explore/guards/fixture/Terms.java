package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

// An embeddable object whose columns are kept in the table of the entity holding it
@Embeddable
public class Terms {

    @Column(name = "amortization_type")
    @Enumerated(EnumType.STRING)
    private Amortization amortization;

    @Column(name = "term_frequency")
    private Integer frequency;
}
