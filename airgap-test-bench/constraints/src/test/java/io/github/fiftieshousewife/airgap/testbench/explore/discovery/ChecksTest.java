package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.flow.ControlFlow;
import io.github.fiftieshousewife.airgap.testbench.explore.flow.Reach;
import io.github.fiftieshousewife.airgap.testbench.explore.validators.Origin;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class ChecksTest {

    private static List<String> checksBefore(final String name) throws IOException, AnalyzerException {
        return checksBefore("TermValidator", name);
    }

    private static List<String> checksBefore(final String type, final String name)
            throws IOException, AnalyzerException {
        final MethodNode method = FixtureMethods.method(type, name);
        final String owner = FixtureMethods.FIXTURE + type;
        final int at = new ErrorSites(Collections.emptySet()).in(method).get(0);
        final Checks checks = new Checks(owner, method);
        return new Reach(ControlFlow.of(owner, method)).of(at).stream().map(checks::of)
                .map(check -> check.map(ChecksTest::shown).orElse("?")).collect(Collectors.toList());
    }

    private static String shown(final Check check) {
        return String.format(Locale.ROOT, "%s %s %s", shown(check.getLeft()), check.getOperator(),
                shown(check.getRight()));
    }

    private static String shown(final Origin origin) {
        if (origin.getParameter() >= 0) {
            return "parameter " + origin.getParameter();
        }
        return origin.getConstant() == null ? origin.getPath() : origin.getConstant();
    }

    @Test
    @DisplayName("A range's throw is reached below its minimum, or at least the minimum and above its maximum")
    void readsARangesComparisonsForTheSideThatThrows() throws IOException, AnalyzerException {
        assertThat(checksBefore("validate"))
                .containsExactlyInAnyOrder("parameter 0 > 4", "parameter 0 < 1", "parameter 0 >= 1");
    }

    @Test
    @DisplayName("A value read from the body by name is compared under that name")
    void readsTheFieldABodyReadNames() throws IOException, AnalyzerException {
        assertThat(checksBefore("readFrom")).containsExactly("termFrequency == null");
    }

    @Test
    @DisplayName("A nested throw's checks are its own and the one around it, each for the side that leads in")
    void readsNestedChecks() throws IOException, AnalyzerException {
        assertThat(checksBefore("named")).containsExactly("parameter 1 == null", "parameter 0 > 0");
    }

    @Test
    @DisplayName("A flag is compared with false, not with the 0 the JVM tests it by, wherever its value came from")
    void comparesAFlagWithFalse() throws IOException, AnalyzerException {
        assertAll(
                () -> assertThat(checksBefore("MailedValidator", "check")).containsExactly("mailed != false"),
                () -> assertThat(checksBefore("MailedValidator", "checkFlag"))
                        .containsExactly("parameter 0 != false"),
                () -> assertThat(checksBefore("MailedValidator", "checkCall")).containsExactly("mailed != false"));
    }
}
