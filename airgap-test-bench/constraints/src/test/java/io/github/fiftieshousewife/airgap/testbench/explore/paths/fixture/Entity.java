package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

public class Entity {

    private int term;

    public Entity(final int term) {
        this.term = term;
        if (this.term > 360) {
            throw new IllegalArgumentException("term.too.long");
        }
    }

    public void woven(final int term) {
        _persistence_set_term(term);
        if (_persistence_get_term() < 1) {
            throw new IllegalArgumentException("term.too.short");
        }
    }

    public int _persistence_get_term() {
        return term;
    }

    public void _persistence_set_term(final int value) {
        this.term = value;
    }
}
