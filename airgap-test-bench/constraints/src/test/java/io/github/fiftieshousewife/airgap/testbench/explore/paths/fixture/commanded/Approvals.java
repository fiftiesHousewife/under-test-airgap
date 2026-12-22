package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public class Approvals {

    private final List<String> saved = new ArrayList<>();
    private final PendingRepository pending;
    private final BooleanSupplier checkerOnly;

    public Approvals(final PendingRepository pending, final BooleanSupplier checkerOnly) {
        this.pending = pending;
        this.checkerOnly = checkerOnly;
    }

    public void create(final String text) {
        if (!checkerOnly.getAsBoolean()) {
            final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
            saved.add(body.get("name").getAsString());
            return;
        }
        if (!pending.findPending("PRODUCT").isPresent()) {
            throw new IllegalStateException("not.pending");
        }
        saved.add("approved");
    }
}
