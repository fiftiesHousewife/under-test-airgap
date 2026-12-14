package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.lookups;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.LoanCreate.failed;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.CreateTries;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Field;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.FirstBodies;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.RowConditions;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

// A field's example that a row holds by its id but not by a stricter lookup, as a deposit product's id is read by its
// id and its type: a product of another type holds the example
class StricterExampleTest {

    private static final String TABLE = "m_shared_product";
    private static final int MOST_TRIES = 10;

    @Test
    void sendsTheIdOfARowThatMeetsTheStricterLookupInPlaceOfTheExample() {
        final CreateTries tries = tries(Field.builder().name("termProductId").type("integer").example("1").build(),
                lookup -> lookup.getConditions().getOwn().containsKey("product_type") ? Optional.of("2")
                        : Optional.of("1"));

        assertThat(tries.after(answer("1")).getBody()).containsEntry("termProductId", "2");
    }

    @Test
    void asksForARowWhenNoRowMeetsTheStricterLookupOfARequiredField() {
        final CreateTries tries = tries(lookup -> lookup.getConditions().getOwn().containsKey("product_type")
                ? Optional.empty() : Optional.of("1"));

        assertThat(tries.after(failed(404, "Term deposit product with identifier 1 does not exist", ofType()))
                .getStep()).isEqualTo(Next.Step.NEEDS_ROW);
    }

    @Test
    void sendsTheRowMadeByAnotherCreateWhenTheBodyIsSentAgainAfterAskingForARow() {
        final Field product = Field.builder().name("termProductId").type("integer").example("1").build();
        final AtomicBoolean termMade = new AtomicBoolean();
        final CreateTries tries = tries(product, lookup -> !lookup.getConditions().getOwn().containsKey("product_type")
                ? Optional.of("1") : Optional.of("2").filter(ignored -> termMade.get()));
        final List<Map<String, String>> bodies = new ArrayList<>();
        sentUntilAnEnd(tries, Next.send(tries.body()), bodies);
        termMade.set(true);
        final Next again = sentUntilAnEnd(tries, Next.send(tries.body()), bodies);

        assertThat(bodies.get(bodies.size() - 1)).as("%s after %s", again, bodies).containsEntry("termProductId", "2");
    }

    @Test
    void asksForARowOnceTheFieldTurnsOutRequiredAfterItsExampleMissedTheStricterLookup() {
        final Field product = Field.builder().name("termProductId").type("integer").example("1").build();
        final CreateTries tries = tries(product, lookup -> lookup.getConditions().getOwn().containsKey("product_type")
                ? Optional.empty() : Optional.of("1"));
        final List<Map<String, String>> bodies = new ArrayList<>();
        final Next next = sentUntilAnEnd(tries, Next.send(tries.body()), bodies);

        assertThat(next.getStep()).as("%s after %s", next, bodies).isEqualTo(Next.Step.NEEDS_ROW);
    }

    private static Next sentUntilAnEnd(final CreateTries tries, final Next first,
            final List<Map<String, String>> bodies) {
        Next next = first;
        while (next.getStep() == Next.Step.SEND && bodies.size() < MOST_TRIES) {
            bodies.add(next.getBody());
            next = tries.after(answer(next.getBody().get("termProductId")));
        }
        return next;
    }

    // As the application answers: a product that isn't a term product, one that doesn't exist, or none sent
    private static TryOutcome answer(final String product) {
        if (product == null) {
            return failed(400, error("termProductId", "The parameter `termProductId` is mandatory."));
        }
        if ("2".equals(product)) {
            return TryOutcome.builder().status(200).text("{\"resourceId\":1}").build();
        }
        if ("1".equals(product)) {
            return TryOutcome.builder().status(404)
                    .text(error("id", "Term deposit product with identifier 1 does not exist"))
                    .lookups(List.of(byKey(product, true), ofType())).misses(List.of(byKey(product, true), ofType()))
                    .build();
        }
        return TryOutcome.builder().status(404)
                .text(error("id", String.format(Locale.ROOT, "Product with identifier %s does not exist", product)))
                .lookups(List.of(byKey(product, false))).misses(List.of(byKey(product, false))).build();
    }

    private static String error(final String field, final String message) {
        return String.format(Locale.ROOT,
                "{\"errors\":[{\"parameterName\":\"%s\",\"developerMessage\":\"%s\"}]}", field, message);
    }

    private static Lookup byKey(final String value, final boolean found) {
        return Lookup.builder().table(TABLE).column("id").value(value).found(found).referred(true).conditions(
                RowConditions.builder().table(TABLE).lookedUpBy("id").own(Map.of()).build()).build();
    }

    private static CreateTries tries(final Function<Lookup, Optional<String>> rows) {
        return tries(Field.builder().name("termProductId").type("integer").example("1").required(true).build(), rows);
    }

    private static CreateTries tries(final Field product, final Function<Lookup, Optional<String>> rows) {
        return new CreateTries(Map.of("termProductId", product), rows,
                new FirstBodies(new UniqueValueMarkers(), LocalDate.of(2026, 12, 14), "test")
                        .of("POST /termdeposits", Collections.singletonList(product)));
    }

    private static Lookup ofType() {
        return Lookup.builder().table(TABLE).column("id").value("1").referred(true).conditions(RowConditions
                .builder().table(TABLE).lookedUpBy("id").own(Map.of("product_type", "2")).build()).build();
    }
}
