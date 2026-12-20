package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.calls.Analysed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Parsing;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.run.InProcessMethodRuns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import static org.assertj.core.api.Assertions.assertThat;

class MethodRunVerdictsTest {

    private static final MethodRuns RUNS = new InProcessMethodRuns(MethodRunVerdictsTest.class.getClassLoader());

    @Test
    @DisplayName("A known kind, a number in the locale's form and a date in the body's format leave every path clear")
    void clearsEveryPathForValuesTheMethodsAccept() throws AnalyzerException {
        assertThat(verdicts(body(1, "12", "01 January 2024"))).allSatisfy(
                (ignored, verdict) -> assertThat(verdict).isEqualTo(Verdict.CLEAR));
    }

    @Test
    @DisplayName("An enum's lookup of an unknown code fires its path")
    void firesALookupOfAnUnknownCode() throws AnalyzerException {
        assertThat(verdicts(body(9, "12", "01 January 2024"))).containsEntry("kind.invalid", Verdict.FIRES);
    }

    @Test
    @DisplayName("A number the locale can't parse fires the catch block's path")
    void firesTheCatchBlockOfANumbersParse() throws AnalyzerException {
        assertThat(verdicts(body(1, "twelve", "01 January 2024"))).containsEntry("amount.invalid", Verdict.FIRES);
    }

    @Test
    @DisplayName("A number parsed in the locale is compared as the number")
    void comparesTheParsedNumber() throws AnalyzerException {
        assertThat(verdicts(body(1, "5,000", "01 January 2024"))).containsEntry("amount.too.large", Verdict.FIRES);
    }

    @Test
    @DisplayName("A date not in the body's format fires the date's catch block")
    void firesTheCatchBlockOfADatesParse() throws AnalyzerException {
        assertThat(verdicts(body(1, "12", "2024-01-01"))).containsEntry("date.invalid", Verdict.FIRES);
    }

    private static Map<String, Object> body(final int kind, final String amount, final String date) {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("kind", kind);
        body.put("amount", amount);
        body.put("locale", "en");
        body.put("date", date);
        body.put("dateFormat", "dd MMMM yyyy");
        return body;
    }

    private static Map<String, Verdict> verdicts(final Object body) throws AnalyzerException {
        final Map<String, Verdict> verdicts = new TreeMap<>();
        final List<PathTo> paths = Analysed.pathsTo(Parsing.class, "create", "(Ljava/lang/String;)V");
        for (final PathTo path : paths) {
            verdicts.merge(path.getSite().code(), new Verdicts(body, ChainRows.NONE, RUNS).of(path),
                    (one, other) -> one.compareTo(other) <= 0 ? one : other);
        }
        return verdicts;
    }
}
