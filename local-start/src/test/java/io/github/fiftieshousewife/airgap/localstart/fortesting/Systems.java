package io.github.fiftieshousewife.airgap.localstart.fortesting;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// Systems as a settings file lists them, for the tests
final class Systems {

    private Systems() {
    }

    static ExternalSystem database(final String id, final String approach, final String... settings) {
        final Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", id);
        entry.put("addresses", Collections.singletonList("jdbc:postgresql://db.example.invalid:5432/" + id));
        entry.put("approach", approach);
        entry.put("settings", Arrays.asList(settings));
        return ExternalSystem.of(entry);
    }
}
