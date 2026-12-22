package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import static io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Refusals.refuse;
import static io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Refusals.text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

public class Iterated {
    public void skipped(final String json) {
        final Iterator<String> it = Arrays.asList(text(json).split(",")).iterator();
        it.next();
        while (it.hasNext()) {
            if ("head".equals(it.next())) {
                throw new IllegalArgumentException("head.again");
            }
        }
    }

    public void paired(final String json) {
        final Iterator<String> it = Arrays.asList(text(json).split(",")).iterator();
        while (it.hasNext()) {
            final String name = it.next();
            it.next();
            if ("value".equals(name)) {
                throw new IllegalArgumentException("value.as.name");
            }
        }
    }

    public void removed(final String json) {
        final List<String> parts = new ArrayList<>(Arrays.asList(text(json).split(",")));
        parts.remove(0);
        for (final String p : parts) {
            if ("head".equals(p)) {
                throw new IllegalArgumentException("head.again");
            }
        }
    }

    public void any(final String json) {
        boolean seen = false;
        for (final String p : Arrays.asList(text(json).split(","))) {
            seen = seen || !p.isEmpty();
        }
        refuse(seen, "any.item");
    }

    public void zipped(final String json) {
        final Iterator<String> it = Arrays.asList(text(json).split(",")).iterator();
        for (final String round : Arrays.asList("1", "2", "3")) {
            if (it.hasNext()) {
                refuse("y".equals(it.next()), "y.found." + round);
            }
        }
    }
}
