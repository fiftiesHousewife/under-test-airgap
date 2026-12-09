package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A success is a 2xx, but not a form sent that wrote nothing and responded at its own address: the form shown again
class OutcomesTest {

    private static Map<String, Object> sent(final String type, final String endedAt, final List<String> writes) {
        final Map<String, Object> behaviour = new LinkedHashMap<>();
        behaviour.put("method", "POST");
        behaviour.put("address", "http://localhost:8080/owners/1/pets/new");
        behaviour.put("status", 200);
        behaviour.put("ended_at", endedAt);
        behaviour.put("writes", writes);
        behaviour.put("request", Collections.singletonMap("content_type", type));
        return behaviour;
    }

    @Test
    void countsAFormShownAgainAsNoSuccessButAFormThatWroteAnAnswerAtItsAddressOrJsonAsOne() {
        final String form = "application/x-www-form-urlencoded";
        assertThat(Arrays.asList(sent(form, "/owners/1/pets/new", List.of()),
                sent(form, "/owners/1/pets/new", List.of("pets")), sent(form, "/owners/1", List.of()),
                sent("application/json", "/owners/1/pets/new", List.of())).stream().map(Outcomes::isSuccess)
                .collect(Collectors.toList())).containsExactly(false, true, true, true);
    }
}
