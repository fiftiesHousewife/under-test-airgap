package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.reading;

import java.util.HashMap;
import java.util.Map;

// A request's body as an application's command reads it, each value by its parameter's name
public final class Command {

    private final Map<String, Object> values;

    public Command(final Map<String, Object> values) {
        this.values = new HashMap<>(values);
    }

    public boolean parameterExists(final String name) {
        return values.containsKey(name);
    }

    public Integer integerValueOfParameterNamed(final String name) {
        return (Integer) values.get(name);
    }

    public Settings settings() {
        return new Settings(values);
    }

    public String stringValueOfParameterNamed(final String name) {
        return (String) values.get(name);
    }
}
