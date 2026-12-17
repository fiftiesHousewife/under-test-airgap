package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.lookups;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "m_client")
public class Client {

    @Id
    @Column(name = "client_id")
    private Long id;

    public Long getId() {
        return id;
    }
}
