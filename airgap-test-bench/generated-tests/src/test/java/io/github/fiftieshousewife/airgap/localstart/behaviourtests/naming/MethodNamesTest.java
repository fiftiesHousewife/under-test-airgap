package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

// A test whose name an earlier test in its class has is told apart by Again, and its display name by "again", once
// for each earlier one
class MethodNamesTest {

    @Test
    void namesARepeatedRequestAgainInItsMethodAndItsDisplayName() {
        final MethodNames names = new MethodNames(Optional.empty());
        final Map<String, Object> behaviour = Collections.singletonMap("status", 200);
        final String[] methods = Stream.generate(() -> names.of(behaviour, "/formats/{id}")).limit(3)
                .toArray(String[]::new);
        assertThat(Arrays.stream(methods).map(method -> method.substring(method.indexOf("Succeeds"))
                + "|" + MethodNames.againIn(method)).collect(Collectors.toList()))
                .containsExactly("Succeeds|", "SucceedsAgain| again", "SucceedsAgainAgain| again again");
    }
}
