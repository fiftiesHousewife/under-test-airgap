package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.openapi.Sent;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.List;
import org.h2.api.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Why an endpoint stopped, read from its last try's status and the codes the SQL record gained while it was sent: an
// INSERT naming a column its table lacks, as an application whose entity maps a column its migrations never made
// sends, is the schema's; the lines written before the run are left out
class StopReasonTest {

    private static final String OFFICE_TRANSACTIONS = "POST /api/officetransactions";

    @Test
    void anInsertNamingAColumnItsTableLacksStopsOnTheSchema(@TempDir final Path folder) throws IOException {
        final Path record = folder.resolve("calls-sql.jsonl");
        Files.write(record, "{\"line\":\"rejected\",\"id\":\"before\",\"code\":42102}\n{\"line\":\"rows\""
                .getBytes(StandardCharsets.UTF_8));
        final TriesFile tries = triedOnce(record,
                ",\"id\":\"before\"}\n{\"line\":\"rejected\",\"id\":\"insert\",\"code\":42122}\n");
        final EndpointOutcome outcome = EndpointOutcome.of(OFFICE_TRANSACTIONS, Next.stopped("data integrity"), tries);
        assertAll(() -> assertThat(outcome.getCause()).isEqualTo("schema"),
                () -> assertThat(outcome.getDatabaseErrors()).containsExactly(42_122),
                () -> assertThat(outcome.getStatus()).isEqualTo(403),
                () -> assertThat(outcome.getReason()).isEqualTo("data integrity"),
                () -> assertThat(outcome.written()).containsKeys("cause", "reason"));
    }

    @Test
    void aStatementRejectedBeforeTheRunThatRunsAgainIsRejectedAgain(@TempDir final Path folder) throws IOException {
        final Path record = Files.write(folder.resolve("calls-sql.jsonl"),
                "{\"line\":\"rejected\",\"id\":\"insert\",\"code\":42122}\n".getBytes(StandardCharsets.UTF_8));
        assertThat(triedOnce(record, "{\"line\":\"ran\",\"id\":\"insert\",\"request\":true}\n")
                .lastTryErrors(OFFICE_TRANSACTIONS))
                .containsExactly(42_122);
    }

    // As a query sent while the application started, before its migrations made the table, and run since
    @Test
    void aStatementThatGaveAResultSinceItWasRejectedIsNoLongerRejected(@TempDir final Path folder)
            throws IOException {
        final Path record = Files.write(folder.resolve("calls-sql.jsonl"),
                ("{\"line\":\"rejected\",\"id\":\"early\",\"code\":42104}\n"
                        + "{\"line\":\"rows\",\"id\":\"early\",\"rows\":0}\n").getBytes(StandardCharsets.UTF_8));
        assertThat(triedOnce(record, "{\"line\":\"ran\",\"id\":\"early\",\"request\":true}\n")
                .lastTryErrors(OFFICE_TRANSACTIONS))
                .isEmpty();
    }

    // A route the application didn't register responds 404 to every body; one whose own code finds no row responds
    // otherwise to some. A request sent for another route after the endpoint's last try, as an action is, isn't its
    @Test
    void anEndpointWhoseEveryTryRespondedNotFoundIsSwitchedOff(@TempDir final Path folder) throws IOException {
        final Path record = Files.write(folder.resolve("calls-sql.jsonl"), new byte[0]);
        final TriesFile tries = TriesFile.of((route, ignoredBody, ignoredRequest) -> TrySent.builder()
                .status(route.endsWith("other") ? 500 : 404).text("").build(), folder.resolve("tries.jsonl").toFile(),
                record.toFile());
        final Sent request = Sent.builder().method("POST").url(URI.create("http://127.0.0.1:8080/api/twofactor")
                .toURL()).body("{}").build();
        tries.send("POST /api/twofactor", Collections.emptyMap(), request);
        tries.send("POST /api/twofactor", Collections.emptyMap(), request);
        tries.send("POST /api/other", Collections.emptyMap(), request);
        assertAll(() -> assertThat(EndpointOutcome.of("POST /api/twofactor", Next.stopped(""), tries).getCause())
                        .isEqualTo("switched_off"),
                () -> assertThat(tries.lastTryStatus("POST /api/twofactor")).isEqualTo(404),
                () -> assertThat(tries.onlyNotFound("POST /api/other")).isFalse());
    }

    @Test
    void readsH2sOwnCodesForATableOrColumnNotFound() {
        final Next stopped = Next.stopped("");
        assertAll(List.of(ErrorCode.TABLE_OR_VIEW_NOT_FOUND_1, ErrorCode.TABLE_OR_VIEW_NOT_FOUND_WITH_CANDIDATES_2,
                ErrorCode.TABLE_OR_VIEW_NOT_FOUND_DATABASE_EMPTY_1, ErrorCode.COLUMN_NOT_FOUND_1).stream()
                .map(code -> () -> assertThat(StopCause.of(stopped, 400, List.of(code))).isEqualTo(StopCause.SCHEMA)));
    }

    @Test
    void aServerErrorAFailedConstraintAndAWaitAreTheirOwnCauses() {
        assertAll(() -> assertThat(StopCause.of(Next.stopped(""), 500, List.of())).isEqualTo(StopCause.SERVER),
                () -> assertThat(StopCause.of(Next.stopped(""), 400,
                        List.of(ErrorCode.REFERENTIAL_INTEGRITY_VIOLATED_PARENT_MISSING_1)))
                        .isEqualTo(StopCause.VALUES),
                () -> assertThat(StopCause.of(Next.blocked("POST /api/clients"), 0, List.of()))
                        .isEqualTo(StopCause.NOT_SENT));
    }

    @Test
    void anEndpointThatSucceededHoldsNoReason() {
        assertThat(EndpointOutcome.builder().endpoint(OFFICE_TRANSACTIONS).ended("succeeded")
                .table("m_office_transaction").tries(1).build().written())
                .doesNotContainKeys("cause", "reason", "status");
    }

    // The tries file after one try of office transactions, whose request made the record gain the lines given
    private static TriesFile triedOnce(final Path record, final String gained) throws IOException {
        final TriesFile tries = TriesFile.of((ignoredRoute, ignoredBody, ignoredRequest) -> {
            append(record, gained);
            return TrySent.builder().status(403).text("data integrity").build();
        }, record.resolveSibling("tries.jsonl").toFile(), record.toFile());
        tries.send(OFFICE_TRANSACTIONS, Collections.emptyMap(), Sent.builder().method("POST")
                .url(URI.create("http://127.0.0.1:8080/api/officetransactions").toURL()).body("{}").build());
        return tries;
    }

    private static void append(final Path record, final String lines) {
        try {
            Files.write(record, lines.getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        } catch (IOException unwritten) {
            throw new IllegalStateException(unwritten);
        }
    }
}
