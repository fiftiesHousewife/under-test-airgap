package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import jakarta.persistence.Column;

// An entity with no constructor taking nothing, and a check that fails to run on some values
public class Account {

    @Column
    private Integer level;

    public Account(final Integer level) {
        this.level = level;
    }

    public boolean isOpen() {
        return level == 1;
    }
}
