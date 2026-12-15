package io.github.fiftieshousewife.airgap.localstart.fortesting;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Systems as a settings file lists them, for the tests. */
public final class Systems {

    private Systems() {
    }

    /**
     * A database at {@code db.example.invalid}, which never resolves.
     *
     * @param id the system's id, and its database's name
     * @param approach how it is stood in for, such as {@code h2-in-dialect}
     * @param settings the application's settings that name its address
     * @return the system
     */
    public static ExternalSystem database(final String id, final String approach, final String... settings) {
        final Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", id);
        entry.put("addresses", Collections.singletonList("jdbc:postgresql://db.example.invalid:5432/" + id));
        entry.put("approach", approach);
        entry.put("settings", Arrays.asList(settings));
        return ExternalSystem.of(entry);
    }
}
