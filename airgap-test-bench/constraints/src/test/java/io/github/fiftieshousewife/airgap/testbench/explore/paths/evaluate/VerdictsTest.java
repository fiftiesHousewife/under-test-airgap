package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Analysed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.JsonBody;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Supported;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class VerdictsTest {

    private static final String SUBMIT = "(Ljava/lang/String;)V";
    private static final ChainRows ROWS = ChainRows.NONE.with("client", 5,
            Collections.singletonMap("activatedOn", 20));

    @Test
    @DisplayName("A body with every field right leaves every path of the body's reads clear")
    void clearsEveryPathForARightBody() throws AnalyzerException {
        assertThat(verdicts(JsonBody.class, body("ok", "Leeds", 50))).containsOnlyKeys(
                "city.blank", "line.amount", "name.required", "type.number", "type.object")
                .allSatisfy((ignored, verdict) -> assertThat(verdict).isEqualTo(Verdict.CLEAR));
    }

    @Test
    @DisplayName("A blank city and an amount over the limit fire their paths, and the name's stays clear")
    void firesThePathsAWrongBodyMeets() throws AnalyzerException {
        assertThat(verdicts(JsonBody.class, body("ok", "", 200))).containsEntry("city.blank", Verdict.FIRES)
                .containsEntry("line.amount", Verdict.FIRES)
                .containsEntry("name.required", Verdict.CLEAR);
    }

    @Test
    @DisplayName("A name left out fires the presence check")
    void firesAPresenceCheckForAFieldLeftOut() throws AnalyzerException {
        final Map<String, Object> body = body("ok", "Leeds", 50);
        body.remove("name");
        assertThat(verdicts(JsonBody.class, body)).containsEntry("name.required", Verdict.FIRES);
    }

    @Test
    @DisplayName("A key outside the supported names fires the unsupported-field check, and known keys leave it clear")
    void firesTheUnsupportedFieldCheckForAnUnknownKey() throws AnalyzerException {
        final Map<String, Object> known = new LinkedHashMap<>();
        known.put("name", "a");
        final Map<String, Object> unknown = new LinkedHashMap<>(known);
        unknown.put("colour", "red");
        assertThat(Arrays.asList(verdicts(Supported.class, known).get("parameter.unsupported"),
                verdicts(Supported.class, unknown).get("parameter.unsupported")))
                .containsExactly(Verdict.CLEAR, Verdict.FIRES);
    }

    private static Map<String, Object> body(final String name, final String city, final int amount) {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("address", Collections.singletonMap("city", city));
        body.put("lines", Collections.singletonList(Collections.singletonMap("amount", amount)));
        return body;
    }

    private static Map<String, Verdict> verdicts(final Class<?> type, final Object body) throws AnalyzerException {
        final Map<String, Verdict> verdicts = new TreeMap<>();
        final List<PathTo> paths = Analysed.pathsTo(type, type == JsonBody.class ? "submit" : "create", SUBMIT);
        for (final PathTo path : paths) {
            verdicts.merge(path.getSite().code(), new Verdicts(body).of(path), VerdictsTest::worse);
        }
        return verdicts;
    }

    private static Verdict worse(final Verdict one, final Verdict other) {
        return one.compareTo(other) <= 0 ? one : other;
    }

    @Test
    @DisplayName("A row read by id is the row the chain made, its getters what its create request sent")
    void readsTheChainsRowsById() throws AnalyzerException {
        final List<PathTo> paths = Analysed.pathsTo(Loans.class, "create", SUBMIT);
        assertThat(Arrays.asList(
                verdictOf(paths, "submitted.before.activation", loan(5, 10)),
                verdictOf(paths, "submitted.before.activation", loan(5, 30)),
                verdictOf(paths, "client.not.found", loan(6, 30)),
                verdictOf(paths, "client.not.found", loan(5, 30))))
                .containsExactly(Verdict.FIRES, Verdict.CLEAR, Verdict.FIRES, Verdict.CLEAR);
    }

    private static Map<String, Object> loan(final int clientId, final int submittedOn) {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("clientId", clientId);
        body.put("submittedOn", submittedOn);
        return body;
    }

    private static Verdict verdictOf(final List<PathTo> paths, final String code, final Object body) {
        return paths.stream()
                .filter(path -> code.equals(path.getSite().code()))
                .map(path -> new Verdicts(body, ROWS).of(path))
                .reduce(VerdictsTest::worse)
                .orElseThrow(() -> new AssertionError(String.format(Locale.ROOT, "no path to %s in %s", code, paths)));
    }
}
