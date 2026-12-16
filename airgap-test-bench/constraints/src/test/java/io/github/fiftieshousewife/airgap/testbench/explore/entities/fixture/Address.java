package io.github.fiftieshousewife.airgap.testbench.explore.entities.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
@SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Read only as a class file")
public class Address {

    @Column(name = "street")
    private String street;

    private Address previous;
}
