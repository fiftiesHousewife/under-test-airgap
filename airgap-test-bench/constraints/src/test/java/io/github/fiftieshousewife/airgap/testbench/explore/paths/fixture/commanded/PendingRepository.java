package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import java.util.Optional;

public interface PendingRepository {

    Optional<String> findPending(String entity);
}
