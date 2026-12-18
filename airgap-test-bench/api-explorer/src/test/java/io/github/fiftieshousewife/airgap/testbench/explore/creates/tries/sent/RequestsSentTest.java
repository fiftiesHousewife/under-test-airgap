package io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.sent;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.field;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.reference;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.TryOutcome;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RequestsSentTest {

    private static List<Function<Map<String, String>, TryOutcome>> failures() {
        final List<Function<Map<String, String>, TryOutcome>> failures = new ArrayList<>(named());
        failures.addAll(Collections.nCopies(2, ignored -> LoanCreate.failed(500, "error")));
        failures.addAll(Collections.nCopies(4, ignored -> LoanCreate.failed(400, "an error naming no field")));
        return failures;
    }

    private static List<Function<Map<String, String>, TryOutcome>> named() {
        return Arrays.asList(
                body -> TryOutcome.builder().status(403).text("duplicate").clash(body.get("externalId")).build(),
                ignored -> LoanCreate.failed(400, "The parameter dateFormat is invalid for locale en_GB"),
                body -> LoanCreate.failed(400, "The parameter productId is invalid",
                        reference("m_product_loan", body.get("productId"))),
                ignored -> TryOutcome.builder().status(400).text("groupId is mandatory")
                        .requiredField("groupId").build(),
                ignored -> TryOutcome.builder().status(400).text("Unrecognized field")
                        .notTakenField("enableDownPayment")
                        .build(),
                ignored -> LoanCreate.failed(400, "submittedOnDate must be after the run's date"),
                ignored -> LoanCreate.failed(400, "loanType must be one of individual, group"),
                ignored -> TryOutcome.builder().status(400).text("Value too long")
                        .tooLong(Map.of("external_id", 4))
                        .build());
    }

    private static List<String> sent() {
        final CreateTries tries = tries(fields(field("loanType", "string", "individual"),
                Field.builder().name("role").type("string").example("PAYER")
                        .allowed(Arrays.asList("PAYER", "PAYEE")).build()));
        final List<String> sent = new ArrayList<>();
        sent.add("SEND " + tries.body());
        for (final Function<Map<String, String>, TryOutcome> failure : failures()) {
            final Next next = tries.after(failure.apply(tries.body()));
            sent.add(next.getStep() + " " + next.getBody());
        }
        return sent;
    }

    @Test
    @DisplayName("A create's tries send the approved bodies, one after each failure")
    void sendsTheApprovedBodies() throws IOException {
        assertThat(sent()).containsExactlyElementsOf(approved());
    }

    private static List<String> approved() throws IOException {
        try (InputStream in = RequestsSentTest.class.getResourceAsStream("requests-sent.txt")) {
            return Arrays.asList(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n"));
        }
    }
}
