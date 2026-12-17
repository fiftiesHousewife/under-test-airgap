package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.lookups;

import java.util.Optional;

public interface Repository<T, I> {

    Optional<T> findById(I id);

    Optional<T> findByExternalId(String externalId);
}
