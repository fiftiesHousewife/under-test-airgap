package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;

// A mapped superclass whose column an entity extending it keeps
@MappedSuperclass
public abstract class Owned {

    @Column(name = "currency_code")
    @Enumerated(EnumType.STRING)
    private Currency currency;
}
