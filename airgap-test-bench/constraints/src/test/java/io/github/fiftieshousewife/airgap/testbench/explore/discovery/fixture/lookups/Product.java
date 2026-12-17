package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.lookups;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "m_product")
public class Product {

    @Id
    private Long id;

    public Long getId() {
        return id;
    }
}
