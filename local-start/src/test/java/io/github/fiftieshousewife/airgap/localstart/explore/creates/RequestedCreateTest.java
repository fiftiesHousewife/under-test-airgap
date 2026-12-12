package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.fields;
import static io.github.fiftieshousewife.airgap.localstart.explore.creates.LoanCreate.tries;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A create's tries sent in turn: a try that failed on a row's state, once the row is put in the state that passes,
// is sent again as it was; any other failure goes to the rules for the next try
class RequestedCreateTest {

    private static final RowMaker NO_ROWS = ignored -> Optional.of(Next.stopped("no rows"));
    private final List<Map<String, String>> sent = new ArrayList<>();

    private RequestedCreate create(final List<Boolean> changed, final Integer... statuses) {
        final Iterator<Integer> status = Arrays.asList(statuses).iterator();
        final Iterator<Boolean> states = changed.iterator();
        return RequestedCreate.builder().route("POST /loans").tries(tries(fields())).reading(new TryReading(
                Collections.emptyList())).sender(body -> {
                    sent.add(body);
                    return TrySent.builder().status(status.next()).text("The Loan can not be made").lines("")
                            .build();
                }).states(ignored -> states.hasNext() && states.next()).build();
    }

    @Test
    void sendsTheSameBodyAgainOnceARowIsPutInTheStateThatPasses() {
        final Next end = create(Arrays.asList(true), 403, 200).run(NO_ROWS);

        assertAll(
                () -> assertThat(end.getStep()).isEqualTo(Next.Step.MADE),
                () -> assertThat(sent).hasSize(2),
                () -> assertThat(sent.get(1)).isEqualTo(sent.get(0)));
    }

    @Test
    void handsAFailureNoRowStateChangesToTheRules() {
        create(Arrays.asList(false, false), 403, 403, 200).run(NO_ROWS);

        assertThat(sent.get(1)).isNotEqualTo(sent.get(0));
    }

    @Test
    void asksAfterEachTryWhetherARowsStateChanged() {
        final List<Integer> statuses = new ArrayList<>();
        RequestedCreate.builder().route("POST /loans").tries(tries(fields())).reading(new TryReading(
                Collections.emptyList())).sender(ignored -> TrySent.builder().status(200).text("").lines("").build())
                .states(outcome -> {
                    statuses.add(outcome.getStatus());
                    return false;
                }).build().run(NO_ROWS);

        assertThat(statuses).containsExactly(200);
    }

    @Test
    void readsTheNamesTheCodeReadANullByAtTheFrameOfTheFaultATryMet() {
        final Iterator<Integer> status = Arrays.asList(500, 200).iterator();
        final Fault fault = new Fault("", "java.lang.NullPointerException", "a.B.c:1");
        RequestedCreate.builder().route("POST /loans").tries(tries(fields())).reading(new TryReading(
                Collections.emptyList())).sender(body -> {
                    sent.add(body);
                    return TrySent.builder().status(status.next()).text("{}").fault(fault).lines("").build();
                }).nullKeys(ignored -> Collections.singletonMap("graceDays", "integer")).build()
                .run(NO_ROWS);

        assertThat(sent.get(1)).containsEntry("graceDays", "1");
    }

    @Test
    void readsTheValuesTheCodeTakesForEachFieldNearTheFrameOfTheFaultATryMet() {
        final Iterator<Integer> status = Arrays.asList(400, 200).iterator();
        final Fault fault = new Fault("", "java.lang.IllegalArgumentException", "a.b.c.D.e:1");
        RequestedCreate.builder().route("POST /loans").tries(tries(fields())).reading(new TryReading(
                Collections.emptyList())).sender(body -> {
                    sent.add(body);
                    return TrySent.builder().status(status.next()).text("{}").fault(fault).lines("").build();
                }).codeValues((ignored, names) -> names.contains("locale")
                        ? Collections.singletonMap("locale", Arrays.asList("en", "fr"))
                        : Collections.emptyMap()).build().run(NO_ROWS);

        assertThat(sent.get(1)).containsEntry("locale", "en");
    }
}
