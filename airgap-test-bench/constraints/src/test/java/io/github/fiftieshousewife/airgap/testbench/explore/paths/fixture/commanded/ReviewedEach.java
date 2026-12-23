package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class ReviewedEach {

    private final List<String> saved = new ArrayList<>();
    private final BooleanSupplier checkerOnly;

    public ReviewedEach(final BooleanSupplier checkerOnly) {
        this.checkerOnly = checkerOnly;
    }

    public void reviewed(final String text) {
        each(item -> {
            if (open()) {
                saved.add(item);
            }
        }, text);
    }

    private static void each(final Consumer<String> check, final String text) {
        check.accept(text);
    }

    private boolean open() {
        return !checkerOnly.getAsBoolean();
    }
}
