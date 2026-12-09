package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

// The JSON body the explorer sends an operation whose document gives it none, or only a single value such as a
// string, once the application has shown it reads an object: an object holding each value given a field the document
// doesn't place elsewhere, such as one a 400 said was missing, as text
final class OpenBody implements FilledBody {

    private final Set<String> placed;

    OpenBody(final Set<String> placed) {
        this.placed = placed;
    }

    @Override
    public Map<String, Object> filled(final Map<String, String> values) {
        final Map<String, Object> object = new LinkedHashMap<>();
        values.forEach((name, value) -> {
            if (!placed.contains(name)) {
                object.put(name, value);
            }
        });
        return object;
    }
}
