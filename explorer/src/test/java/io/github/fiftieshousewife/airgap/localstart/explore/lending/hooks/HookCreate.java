package io.github.fiftieshousewife.airgap.localstart.explore.lending.hooks;

import java.util.LinkedHashMap;
import java.util.Map;

// A hook's request bound to a class, as a JSON library binds it: its settings a map of text by name, null when the
// body has none
public final class HookCreate {

    private final String name;
    private final Map<String, String> config;

    HookCreate(final String name, final Map<String, String> config) {
        this.name = name;
        this.config = config == null ? null : new LinkedHashMap<>(config);
    }

    public String getName() {
        return name;
    }

    public Map<String, String> getConfig() {
        return config == null ? null : new LinkedHashMap<>(config);
    }
}
