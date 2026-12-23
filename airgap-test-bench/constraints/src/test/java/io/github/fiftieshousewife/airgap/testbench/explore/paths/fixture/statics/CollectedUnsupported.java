package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CollectedUnsupported {

    private static final Set<String> SUPPORTED = new HashSet<>(Arrays.asList("name", "amount"));
    private final Gson gson = new Gson();

    public void create(final String text) {
        final Type typeOfMap = new TypeToken<Map<String, Object>>() { }.getType();
        check(typeOfMap, text, SUPPORTED);
    }

    private void check(final Type type, final String text, final Collection<String> supported) {
        final Map<?, ?> body = gson.fromJson(text, type);
        final List<Object> unsupported = new ArrayList<>();
        for (final Object key : body.keySet()) {
            if (!supported.contains(key)) {
                unsupported.add(key);
            }
        }
        if (!unsupported.isEmpty()) {
            throw new IllegalArgumentException("unknown.field");
        }
    }
}
