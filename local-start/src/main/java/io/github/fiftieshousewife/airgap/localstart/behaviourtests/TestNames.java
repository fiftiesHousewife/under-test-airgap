package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.Description;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.MethodNames;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Each test's method name and display name in a class, told apart from the class's first test by the values that
// differ from its request's (see Description)
final class TestNames {

    private TestNames() {
    }

    static void addTo(final List<Map<?, ?>> tests) {
        final Optional<Map<String, String>> reference = tests.stream().findFirst()
                .map(test -> Values.textMap(test, "values"));
        final MethodNames names = new MethodNames(reference);
        tests.forEach(test -> {
            final String path = Values.text(test, BehaviourTests.GROUPED_PATH, "/");
            @SuppressWarnings("unchecked") final Map<Object, Object> named = (Map<Object, Object>) test;
            named.put(BehaviourTests.TEST_NAME, names.of(test, path));
            named.put(BehaviourTests.DISPLAY_NAME, Description.displayed(test, reference, path));
        });
    }
}
