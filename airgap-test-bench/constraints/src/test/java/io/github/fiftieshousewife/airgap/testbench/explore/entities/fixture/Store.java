package io.github.fiftieshousewife.airgap.testbench.explore.entities.fixture;

public interface Store<T, K> {

    T save(T row);

    T findById(K id);
}
