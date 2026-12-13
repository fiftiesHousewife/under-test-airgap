package io.github.fiftieshousewife.airgap.localstart.explore.lending.deposits;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Map;

// A deposit product's terms, an entity embedding its pre-closure rules, built from its row as JPA builds it: the
// embedded object null when each of its columns is NULL
@Entity
@Table(name = "m_deposit_product_terms")
public class DepositTerms {

    @Id
    private final Long id;

    @Embedded
    private final PreClosureDetail preClosure;

    DepositTerms(final Long id, final PreClosureDetail preClosure) {
        this.id = id;
        this.preClosure = preClosure;
    }

    static DepositTerms of(final Map<String, Object> row) {
        final Object applicable = row.get("m_deposit_product_terms.pre_closure_penal_applicable");
        final Object interest = row.get("m_deposit_product_terms.pre_closure_penal_interest");
        return new DepositTerms((Long) row.get("m_deposit_product_terms.id"),
                applicable == null && interest == null ? null
                        : new PreClosureDetail((Boolean) applicable, (Number) interest));
    }

    public PreClosureDetail preClosureDetail() {
        return preClosure;
    }

    public Long getId() {
        return id;
    }
}
