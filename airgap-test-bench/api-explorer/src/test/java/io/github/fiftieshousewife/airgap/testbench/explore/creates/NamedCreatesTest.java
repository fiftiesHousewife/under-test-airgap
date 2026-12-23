package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.net.MalformedURLException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NamedCreatesTest {

    @Test
    @DisplayName("A named create runs with the creates its path is under, and with no other")
    void runsTheNamedCreateWithItsParents() {
        assertThat(Stream.of("POST /loans", "POST /loans/{loanId}/charges", "POST /loansx", "GET /loans",
                "POST /clients")
                .filter(create -> NamedCreates.isUnder("POST /loans/{loanId}/charges", create)))
                .containsExactly("POST /loans", "POST /loans/{loanId}/charges");
    }

    @Test
    @DisplayName("A POST whose path ends in a word is a create; one ending in an id, or another method, isn't")
    void takesAPostWhosePathEndsInAWordAsACreate() throws MalformedURLException {
        final List<Operation> operations = new ArrayList<>();
        for (final String route : List.of("POST /loans", "POST /loans/%7BloanId%7D", "GET /loans",
                "POST /loans/%7BloanId%7D/charges")) {
            final String[] parts = route.split(" ");
            operations.add(Operation.builder().method(parts[0]).url(Urls.of("http://localhost:1" + parts[1])).build());
        }
        assertThat(operations.stream().filter(NamedCreates::isCreate).map(Operation::key))
                .containsExactly("POST /loans", "POST /loans/{loanId}/charges");
    }
}
