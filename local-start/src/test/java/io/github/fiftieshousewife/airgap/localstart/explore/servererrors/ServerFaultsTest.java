package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Requests;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Route;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each server error's exception, as the agent kept it, sorted into its cause by the first rule that matches, and read
// as the 400 the application should have responded with where the explorer can act on it: a field the application
// reads unchecked is sent, a value it can't read is struck off, a missing row is trusted; a value in the SQL's text,
// a statement H2 rejected and a division by zero are only reported; a 2xx is left as it is
class ServerFaultsTest {

    private static final String DOCUMENT = "{\"openapi\": \"3.0.1\", \"paths\": {\"/cashiers\": {\"post\":"
            + " {\"requestBody\": {\"content\": {\"application/json\": {\"schema\": {\"type\": \"object\","
            + " \"properties\": {\"staffId\": {\"type\": \"integer\"}, \"isFullDay\": {\"type\": \"boolean\"}}}}}}}}}}";

    @TempDir
    Path folder;

    private final List<String> seen = new ArrayList<>();
    private final Map<String, String> sent = Collections.singletonMap("staffId", "airgap");
    private ServerFaults faults;
    private Route route;

    @BeforeEach
    void routeAndFaults() throws IOException {
        faults = new ServerFaults(folder.toFile());
        route = Requests.of(ApiDocument.operations(DOCUMENT, Urls.of("http://localhost:8080/")).get(0),
                Collections.emptySet());
    }

    @Test
    void sortsEachServerErrorIntoItsCause() throws IOException {
        read(500, thrown("java.lang.NullPointerException",
                "Cannot invoke \"java.lang.Boolean.booleanValue()\" because \"isFullDay\" is null"));
        read(500, thrown("java.lang.NumberFormatException", "For input string: \"airgap\""));
        read(500, thrown("org.springframework.dao.EmptyResultDataAccessException", "expected 1, actual 0"));
        read(500, thrown("org.springframework.jdbc.BadSqlGrammarException", "bad SQL grammar",
                "org.h2.jdbc.JdbcSQLSyntaxErrorException: Column \"airgap\" not found"));
        read(500, thrown("org.springframework.jdbc.BadSqlGrammarException", "bad SQL grammar",
                "org.h2.jdbc.JdbcSQLSyntaxErrorException: Table \"ppi\" not found"));
        read(500, thrown("org.springframework.dao.DataIntegrityViolationException", "PreparedStatementCallback",
                "org.h2.jdbc.JdbcSQLDataException: Division by zero: \"0.000000\"; SQL statement:"));
        read(200, thrown("java.lang.IllegalStateException", "isFullDay"));
        assertThat(seen).containsExactly(
                "{\"errors\":[{\"field\":\"isFullDay\",\"value\":\"\"}]} a field the application needs and"
                        + " doesn't check for",
                "{\"errors\":[{\"field\":\"staffId\",\"value\":\"airgap\"}]} a value the application doesn't"
                        + " check",
                "{\"errors\":[{\"message\":\"expected 1, actual 0\"}]} a missing row the application doesn't check"
                        + " for",
                " a value the explorer sent reached the SQL's text", " a statement H2 rejected",
                " a calculation on the rows the application reached that divides by zero", " ");
    }

    // An application's own "not found" throws, and the agent keeps the exception; a framework's 404 for an address
    // with no handler throws nothing the agent keeps
    @Test
    void marksA404WhoseRequestMetAnException() throws IOException {
        final Map<String, Object> notFound = thrown("org.example.CashierNotFoundException", "Cashier 7 not found");
        notFound.put("id", faults.nextId());
        Files.write(folder.resolve(ThrownExceptions.FILE), String.format(Locale.ROOT, "%s%n",
                JsonWriting.of(notFound)).getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE);
        final URL url = Urls.of("http://localhost:8080/cashiers");
        final boolean applications = faults.read(new Page(url, 404, "{}"), route, sent).isHandled();
        faults.nextId();
        final boolean frameworks = faults.read(new Page(url, 404, "{}"), route, sent).isHandled();
        assertAll(
                () -> assertThat(applications).isTrue(),
                () -> assertThat(frameworks).isFalse());
    }

    @Test
    void handsBackTheLastRequestsExceptionWithItsMessagesItsClassAndItsFrame() throws IOException {
        final Map<String, Object> thrown = thrown("org.example.ClientNotActiveException", "The Client is not active",
                "java.lang.IllegalStateException: closed");
        thrown.put("id", faults.nextId());
        Files.write(folder.resolve(ThrownExceptions.FILE), String.format(Locale.ROOT, "%s%n", JsonWriting.of(thrown))
                .getBytes(StandardCharsets.UTF_8));

        assertThat(faults.lastThrown()).contains(new Fault("The Client is not active\njava.lang.IllegalStateException:"
                + " closed", "org.example.ClientNotActiveException", "org.example.Cashiers.allocate:161"));
    }

    // The browser sorts a server error's cause first, and the create that sent the request then asks for its fault
    @Test
    void handsBackTheLastRequestsExceptionAgainOnceItsCauseWasSorted() throws IOException {
        read(500, thrown("org.example.ClientNotActiveException", "The Client is not active"));

        assertThat(faults.lastThrown()).map(Fault::getAt).contains("org.example.Cashiers.allocate:161");
    }

    @Test
    void handsBackNothingWhenTheLastRequestMetNoException() throws IOException {
        final Map<String, Object> earlier = thrown("org.example.Missing", "gone");
        earlier.put("id", faults.nextId());
        Files.write(folder.resolve(ThrownExceptions.FILE), String.format(Locale.ROOT, "%s%n", JsonWriting.of(earlier))
                .getBytes(StandardCharsets.UTF_8));
        faults.nextId();

        assertThat(faults.lastThrown()).isEmpty();
    }

    private void read(final int status, final Map<String, Object> thrown) throws IOException {
        thrown.put("id", faults.nextId());
        Files.write(folder.resolve(ThrownExceptions.FILE), String.format(Locale.ROOT, "%s%n", JsonWriting.of(thrown))
                .getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        final URL url = Urls.of("http://localhost:8080/cashiers");
        final Page page = faults.read(new Page(url, status, "{}"), route, sent);
        final String shown = page.getThrown();
        final String cause = shown.isEmpty() ? "" : shown.substring(shown.lastIndexOf(" (") + 2).split(",")[0]
                .replace(")", "");
        seen.add(String.format(Locale.ROOT, "%s %s", page.getErrors(), cause));
    }

    private static Map<String, Object> thrown(final String type, final String message, final String... causes) {
        final Map<String, Object> thrown = new LinkedHashMap<>();
        thrown.put("class", type);
        thrown.put("message", message);
        thrown.put("at", "org.example.Cashiers.allocate:161");
        if (causes.length > 0) {
            thrown.put("causes", Arrays.asList(causes));
        }
        return thrown;
    }
}
