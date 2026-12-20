package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Analysed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.ChainRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdict;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdicts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Dated;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.JsonBody;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.run.InProcessMethodRuns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class ChooserTest {

    private static final String SUBMIT = "(Ljava/lang/String;)V";

    @Test
    @DisplayName("From an empty example, the chosen body leaves every path of the nested JSON fixture clear")
    void choosesABodyThatClearsEveryPath() throws AnalyzerException {
        final List<PathTo> paths = Analysed.pathsTo(JsonBody.class, "submit", SUBMIT);
        final Object body = new Chooser(paths, ChainRows.NONE, MethodRuns.NONE).choose(new LinkedHashMap<>()).getBody();
        assertThat(paths).allSatisfy(path -> assertThat(new Verdicts(body).of(path)).isEqualTo(Verdict.CLEAR));
    }

    @Test
    @DisplayName("A loan's client is the one the chain made, and its date is after the client's activation")
    void choosesTheChainsRowAndADateAfterIt() throws AnalyzerException {
        final List<PathTo> paths = Analysed.pathsTo(Loans.class, "create", SUBMIT);
        final ChainRows rows = ChainRows.NONE.with("client", 7, Collections.singletonMap("activatedOn", 20));
        final Map<String, Object> example = new LinkedHashMap<>();
        example.put("clientId", 1);
        example.put("submittedOn", 1);
        assertThat(new Chooser(paths, rows, MethodRuns.NONE).choose(example).getBody())
                .isEqualTo(loan(7, 20L));
    }

    private static Map<String, Object> loan(final Object clientId, final Object submittedOn) {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("clientId", clientId);
        body.put("submittedOn", submittedOn);
        return body;
    }

    @Test
    @DisplayName("A date that must not be before a row's date is set to that date, in the body's own format")
    void choosesADateNotBeforeTheRowsDate() throws AnalyzerException {
        final List<PathTo> paths = Analysed.pathsTo(Dated.class, "create", SUBMIT);
        final Map<String, Object> client = new LinkedHashMap<>();
        client.put("activationDate", "04 March 2009");
        client.put("dateFormat", "dd MMMM yyyy");
        final Map<String, Object> example = new LinkedHashMap<>();
        example.put("clientId", 3);
        example.put("submittedOnDate", "01 January 2000");
        example.put("dateFormat", "dd MMMM yyyy");
        final Object body = new Chooser(paths, ChainRows.NONE.with("client", 3, client),
                new InProcessMethodRuns(ChooserTest.class.getClassLoader())).choose(example).getBody();
        assertThat(body).isEqualTo(dated("04 March 2009"));
    }

    private static Map<String, Object> dated(final String submittedOnDate) {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("clientId", 3);
        body.put("submittedOnDate", submittedOnDate);
        body.put("dateFormat", "dd MMMM yyyy");
        return body;
    }
}
