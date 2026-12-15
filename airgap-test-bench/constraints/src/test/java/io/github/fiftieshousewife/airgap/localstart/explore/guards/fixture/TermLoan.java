package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

// An entity with an enum kept by name in its superclass and in an embedded object, one kept by position with and
// without an annotation, a text column, and fields kept in no column
@Entity
@Table(name = "m_term_loan")
@SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Read only as a class file")
public class TermLoan extends Owned {

    private static Amortization usual;

    @Column(name = "loan_kind")
    @Enumerated
    private Amortization kind;

    @Embedded
    private Terms terms;

    private Amortization repayment;

    @Column(name = "note")
    private String note;

    private transient Amortization cached;
}
