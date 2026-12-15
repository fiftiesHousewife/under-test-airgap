package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.passing;

import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.reading.Settings;

// A request's body bound to an object, as a framework binds JSON to a class's properties: a getter for its field, and
// one for no field, as a JSON library's getAsJsonObject is
public final class HookRequest {

    private final Settings config;

    public HookRequest(final Settings config) {
        this.config = config;
    }

    public Settings getConfig() {
        return config;
    }

    public Settings getAsSettings() {
        return config;
    }
}
