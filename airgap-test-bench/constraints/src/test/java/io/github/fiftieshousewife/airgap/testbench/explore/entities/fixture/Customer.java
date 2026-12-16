package io.github.fiftieshousewife.airgap.testbench.explore.entities.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

// An entity holding an embeddable object through a field with no annotation, extending a class JPA doesn't map
@Entity
@Table(name = "m_customer")
@SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Read only as a class file")
public class Customer extends Audited {

    private Address address;

    @Column(name = "full_name")
    private String name;
}
