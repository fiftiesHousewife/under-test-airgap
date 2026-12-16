package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TryReading;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Evidence;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

// A create's tries sent in turn: a try that failed on a row's state, once the row is put in the state that passes,
// is sent again as it was; any other failure goes to the rules for the next try
class RequestedCreateTest {

    private static final RowMaker NO_ROWS = ignored -> GivenRow.ended(Next.stopped("no rows"));
    private final List<Map<String, String>> sent = new ArrayList<>();

    private static RequestedCreate.RequestedCreateBuilder loans() {
        return RequestedCreate.builder().route("POST /loans").tries(tries(fields()))
                .reading(new TryReading(Collections.emptyList()));
    }

    // Each body kept, and each try given the next status, then 200, with the text and the fault given
    private Function<Map<String, String>, TrySent> sending(final String text, final Fault fault,
            final Integer... statuses) {
        final Iterator<Integer> status = Arrays.asList(statuses).iterator();
        return body -> {
            sent.add(body);
            return TrySent.builder().status(status.hasNext() ? status.next() : 200).text(text).fault(fault)
                    .lines("").build();
        };
    }

    private RequestedCreate create(final List<Boolean> changed, final Integer... statuses) {
        final Iterator<Boolean> states = changed.iterator();
        return loans().sender(sending("The Loan can not be made", null, statuses))
                .states(ignored -> states.hasNext() && states.next()).build();
    }

    // A try given 400 with the fault given, then 200, the code comparing the locale with en and fr
    private void sentWithLocales(final Fault fault) {
        loans().sender(sending("{}", fault, 400, 200)).codeValues((ignored, paths) -> paths.contains("locale")
                ? List.of(Rule.builder().path("locale").keyword("enum").values(List.of("en", "fr"))
                        .evidence(Evidence.COMPARISON).where("r-1").build())
                : List.of()).build().run(NO_ROWS);
    }

    @Test
    void sendsTheSameBodyAgainOnceARowIsPutInTheStateThatPasses() {
        final Next end = create(Arrays.asList(true), 403, 200).run(NO_ROWS);

        assertAll(
                () -> assertThat(end.getStep()).isEqualTo(Next.Step.SUCCEEDED),
                () -> assertThat(sent).as("the tries, then the required fields alone once made").hasSize(3),
                () -> assertThat(sent.get(1)).isEqualTo(sent.get(0)));
    }

    // A row's state that always seems to change would send the same body for ever: the create's budget of tries ends it
    @Test
    void stopsOnceItHasSentAsManyTriesAsItsBudget() {
        final Next end = loans().sender(body -> {
            sent.add(body);
            return TrySent.builder().status(403).text("The Loan can not be made").lines("").build();
        }).states(ignored -> true).mostTries(5).build().run(NO_ROWS);

        assertAll(
                () -> assertThat(end.getStep()).isEqualTo(Next.Step.FAILED),
                () -> assertThat(sent).hasSize(5));
    }

    @Test
    void handsAFailureNoRowStateChangesToTheRules() {
        create(Arrays.asList(false, false), 403, 403, 200).run(NO_ROWS);

        assertThat(sent.get(1)).isNotEqualTo(sent.get(0));
    }

    @Test
    void asksAfterEachTryWhetherARowsStateChanged() {
        final List<Integer> statuses = new ArrayList<>();
        loans().sender(ignored -> TrySent.builder().status(200).text("").lines("").build())
                .states(outcome -> {
                    statuses.add(outcome.getStatus());
                    return false;
                }).build().run(NO_ROWS);

        assertThat(statuses).containsExactly(200);
    }

    @Test
    void readsTheNamesTheCodeReadANullByAtTheFrameOfTheFaultATryMet() {
        final Fault fault = new Fault("", "java.lang.NullPointerException", "a.B.c:1");
        loans().sender(sending("{}", fault, 500, 200))
                .nullKeys(ignored -> Collections.singletonMap("graceDays", "integer")).build().run(NO_ROWS);

        assertThat(sent.get(1)).containsEntry("graceDays", "1");
    }

    @Test
    void readsTheValuesTheCodeTakesForEachFieldNearTheFrameOfTheFaultATryMet() {
        sentWithLocales(new Fault("", "java.lang.IllegalArgumentException", "a.b.c.D.e:1"));

        assertThat(sent.get(1)).containsEntry("locale", "en");
    }

    // The comparisons a request met are read on every try: a 400 the application wrote itself, with no exception,
    // still gets the values the code compared a field with
    @Test
    void readsTheValuesTheCodeTakesAfterAFailureWithNoFault() {
        sentWithLocales(null);

        assertThat(sent.get(1)).containsEntry("locale", "en");
    }

    // A name the code read at a fault's frame is no field to add when the body sends under it, or sends its items;
    // a key of an object sent empty is
    @Test
    void takesANameAsSentWhenTheBodySendsANestedValueOrAListsItems() {
        final Map<String, String> sent = Map.of("loan.id", "1", "groupMembers[0]", "2", "config", "{}");
        assertAll(
                () -> assertThat(RequestedCreate.underSentValue("groupMembers", sent)).isTrue(),
                () -> assertThat(RequestedCreate.underSentValue("loan.id.value", sent)).isTrue(),
                () -> assertThat(RequestedCreate.underSentValue("group", sent)).isFalse(),
                () -> assertThat(RequestedCreate.underSentValue("config.Payload URL", sent)).isFalse());
    }
}
