package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.embedded;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// An entity embedding an object whose columns may all be NULL, read by a getter not named for its field, and one
// field that isn't embedded
@Entity
@Table(name = "m_product_terms")
public class ProductTerms {

    @Id
    private Long id;

    @Embedded
    private PreClosure preClosure;

    private Long minimumTerm;

    public ProductTerms(final Long id, final PreClosure preClosure, final Long minimumTerm) {
        this.id = id;
        this.preClosure = preClosure;
        this.minimumTerm = minimumTerm;
    }

    public PreClosure preClosureDetail() {
        return preClosure;
    }

    public Long getMinimumTerm() {
        return minimumTerm;
    }

    public Long getId() {
        return id;
    }
}
