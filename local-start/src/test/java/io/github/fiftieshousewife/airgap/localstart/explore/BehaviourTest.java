package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.dates.RelativeDates;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A behaviour keeps what was sent, but only the names of the values the settings give, and sends those from the
// settings again; it keeps where it ended without the session id the server wrote in; read back from its file it is
// the same; and it differs from an approved one only by status, where it ended, or the SQL it sent, in any order.
class BehaviourTest {

    private static Behaviour login() throws IOException {
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("username", "admin");
        values.put("city", "Leeds");
        final Route route = Route.mapped("POST", URI.create("http://127.0.0.1:8080/login.action").toURL());
        final Page page = new Page(URI.create("http://127.0.0.1:8080/index.jsp;jsessionid=A11DC").toURL(), 200, "");
        return Behaviour.sent(route, values, ValueTokens.given(Collections.singletonMap("username", "admin")))
                .answered(page, Arrays.asList("select 1", "select 2"),
                TableUse.of(Collections.emptyList()));
    }

    @Test
    void keepsTheSettingsValuesOnlyByName() throws IOException {
        final Behaviour login = login();
        assertAll(
                () -> assertThat(login.getValues()).containsOnlyKeys("city"),
                () -> assertThat(login.getGiven()).containsExactly("username"),
                () -> assertThat(login.getEndedAt()).isEqualTo("/index.jsp"),
                () -> assertThat(login.valuesWith(Collections.singletonMap("username", "again")))
                        .containsEntry("username", "again").containsEntry("city", "Leeds"));
    }

    @Test
    void readsBackAsWritten(@TempDir final Path folder) throws IOException {
        final File file = folder.resolve(Behaviours.FILE).toFile();
        Behaviours.write(file, Collections.singletonList(login()), new RelativeDates(Clock.systemUTC()));
        final List<Behaviour> read = Behaviours.read(file);
        assertAll(
                () -> assertThat(read).hasSize(1),
                () -> assertThat(read.get(0).differenceFrom(login())).isNull(),
                () -> assertThat(read.get(0).getValues()).isEqualTo(login().getValues()));
    }

    private static Map<String, String> adminOnADay() {
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("username", "admin");
        values.put("on", LocalDate.now(Clock.systemUTC()).plusDays(2).toString());
        return values;
    }

    @Test
    void keepsTheRequestAsSentWithTheSettingsValuesAndDatesNearTodayAsTokensAndTheTablesUsed(@TempDir final Path folder)
            throws IOException {
        final Map<String, String> values = adminOnADay();
        final Route route = Route.mapped("POST", URI.create("http://127.0.0.1:8080/visits").toURL());
        final File file = folder.resolve(Behaviours.FILE).toFile();
        final Page page = new Page(route.getUrl(), 200, "");
        Behaviours.write(file, Collections.singletonList(Behaviour.sent(route, values,
                ValueTokens.given(Collections.singletonMap("username", "admin"))).answered(page,
                Collections.emptyList(), TableUse.of(Collections.singletonList(
                        "insert into Visits (pet_id) select id from pets where name = ?")))),
                new RelativeDates(Clock.systemUTC()));
        final Behaviour kept = Behaviours.read(file).get(0);
        final RequestSent request = kept.getRequest();
        assertAll(
                () -> assertThat(kept.getReads()).containsExactly("pets", "visits"),
                () -> assertThat(kept.getWrites()).containsExactly("visits"),
                () -> assertThat(request.getAddress()).isEqualTo("/visits"),
                () -> assertThat(request.getContentType()).isEqualTo("application/x-www-form-urlencoded"),
                () -> assertThat(request.getBody()).isEqualTo("username={given.username}&on={today+2}"));
    }

    @Test
    void differsOnlyByWhatItAnswered() throws IOException {
        final Behaviour login = login();
        final Behaviour reordered = login.toBuilder().statements(Arrays.asList("select 2", "select 1")).build();
        final Behaviour failed = login.toBuilder().status(500).endedAt("/error").build();
        assertAll(
                () -> assertThat(reordered.differenceFrom(login)).isNull(),
                () -> assertThat(failed.differenceFrom(login)).isEqualTo("POST /login.action: status 500, approved 200;"
                        + " ended at /error, approved /index.jsp"));
    }

    @Test
    void saysAServerErrorReadATableTheExplorerMadeRowsInWithSql() {
        final Behaviour failed = Behaviour.builder().method("POST").address("/search").status(500)
                .reads(Arrays.asList("m_office", "m_loan")).reason("ArithmeticException").build();
        assertAll(
                () -> assertThat(failed.readingRowsOf(Collections.singleton("m_loan")).getReason())
                        .isEqualTo("ArithmeticException; it read m_loan, where the explorer made rows with SQL"),
                () -> assertThat(failed.readingRowsOf(Collections.singleton("m_client")).getReason())
                        .isEqualTo("ArithmeticException"),
                () -> assertThat(failed.toBuilder().status(200).build().readingRowsOf(Collections.singleton("m_loan"))
                        .getReason()).isEqualTo("ArithmeticException"));
    }
}
