package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.rules.Rule;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class PathRulesTest {

    private static List<String> rulesOf(final String name) throws IOException, AnalyzerException {
        final MethodNode method = FixtureMethods.method("TermValidator", name);
        final String owner = FixtureMethods.FIXTURE + "TermValidator";
        final Checks checks = new Checks(owner, method);
        final Reach reach = new Reach(ControlFlow.of(owner, method));
        final PathRules rules = new PathRules(name);
        return new ErrorSites(Collections.emptySet()).in(method).stream().flatMap(site -> reach.paths(site).stream())
                .map(path -> path.stream().map(checks::of).filter(Optional::isPresent).map(Optional::get)
                        .collect(Collectors.toList()))
                .map(rules::of).filter(Optional::isPresent).map(Optional::get).map(PathRulesTest::shown)
                .collect(Collectors.toList());
    }

    private static String shown(final Rule rule) {
        final String when = rule.getWhen() == null ? ""
                : String.format(Locale.ROOT, " when %s is %s", rule.getWhen().getPath(), rule.getWhen().getValues());
        return String.format(Locale.ROOT, "%s %s %s%s", rule.getPath(), rule.getKeyword(), rule.getValues(), when);
    }

    @Test
    @DisplayName("A test that the body holds a field, failing, makes the field required; a length above a bound fails")
    void readsARequiredFieldAndALongestLength() throws IOException, AnalyzerException {
        assertThat(rulesOf("described")).containsExactly("locale required []", "name maxLength [100]");
    }

    @Test
    @DisplayName("A bound checked only when another field is sent a value holds only then")
    void readsABoundUnderAnotherFieldsValue() throws IOException, AnalyzerException {
        assertThat(rulesOf("byType")).containsExactly("minRate minimum [5] when rateType is [2]");
    }

    @Test
    @DisplayName("A field read from the body and found null makes it required")
    void readsANullCheck() throws IOException, AnalyzerException {
        assertThat(rulesOf("readFrom")).containsExactly("termFrequency required []");
    }

    @Test
    @DisplayName("A boolean read from the body that fails when false must be true")
    void readsABooleanThatMustBeTrue() throws IOException, AnalyzerException {
        assertThat(rulesOf("flagged")).containsExactly("active enum [true]");
    }

    @Test
    @DisplayName("A getter on the entry's own parameter, which the body was read into, reads a field of the body")
    void readsAGetterOnTheEntrysParameter() throws IOException, AnalyzerException {
        assertThat(rulesOf("requested")).containsExactly("term required []");
    }
}
