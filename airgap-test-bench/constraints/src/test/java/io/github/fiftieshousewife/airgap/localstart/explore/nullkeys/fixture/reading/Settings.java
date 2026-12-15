package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.reading;

import java.util.HashMap;
import java.util.Map;

// A nested part of a request's body, read by name as a JSON tree is
public final class Settings {

    private final Map<String, Object> values;

    public Settings(final Map<String, Object> values) {
        this.values = new HashMap<>(values);
    }

    @SuppressWarnings("unchecked")
    public Settings child(final String name) {
        return new Settings((Map<String, Object>) values.get(name));
    }

    public Boolean flag(final String name) {
        return (Boolean) values.get(name);
    }
}
