package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.Description;
import io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming.MethodNames;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Each test's method name and display name in a class, told apart from the class's first test by the values that
// differ from its request's (see Description), and from an earlier test with the same request by "again"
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
            final String method = names.of(test, path);
            named.put(BehaviourTests.TEST_NAME, method);
            named.put(BehaviourTests.DISPLAY_NAME, Description.displayed(test, reference, path)
                    + MethodNames.againIn(method));
        });
    }
}
