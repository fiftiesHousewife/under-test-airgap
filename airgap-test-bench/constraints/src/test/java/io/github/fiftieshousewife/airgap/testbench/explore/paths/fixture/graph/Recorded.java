package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph;

import java.util.ArrayList;
import java.util.List;

public class Recorded {

    private final List<String> errors = new ArrayList<>();
    private Object held;

    public Recorded value(final Object v) {
        this.held = v;
        return this;
    }

    public Recorded notNull(final String name) {
        if (held == null) {
            errors.add(name + ".required");
        }
        return this;
    }

    public void create(final String name, final int kind, final List<String> tags) {
        value(name).notNull("name");
        switch (kind) {
            case 1 -> value(tags).notNull("tags");
            case 2 -> value(name).notNull("again");
            default -> throw new IllegalArgumentException("kind.unknown");
        }
        tags.forEach(t -> value(t).notNull("tag"));
        check();
    }

    public void check() {
        if (!errors.isEmpty()) {
            throw new IllegalStateException("invalid");
        }
    }

    public void fixed(final String name) {
        if (mode() == 1) {
            throw new IllegalStateException("mode.one");
        }
        value(name).notNull("name");
    }

    static int mode() {
        return 2;
    }

    public void each(final List<String> tags) {
        for (final String t : tags) {
            if (t.isEmpty()) {
                throw new IllegalArgumentException("tag.empty");
            }
        }
    }
}
