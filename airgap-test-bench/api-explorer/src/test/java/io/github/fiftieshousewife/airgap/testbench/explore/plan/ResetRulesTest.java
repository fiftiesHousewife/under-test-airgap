package io.github.fiftieshousewife.airgap.testbench.explore.plan;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.Response;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.users.PasswordResets;
import java.io.File;
import java.net.URISyntaxException;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("The rules read after a reset fails on a key no row holds")
class ResetRulesTest {

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folder the test classes are in")
    private static File testClasses() throws URISyntaxException {
        return new File(PasswordResets.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    @Test
    @DisplayName("A field a caller passed on the way to a failure of another check, read through a summary, is taken")
    void readsNoFieldNotTakenBeforeTheFailingCheck() throws URISyntaxException {
        final String owner = PasswordResets.class.getName();
        final FrameRules rules = new FrameRules(new ClassFiles(new ClassPathFiles(Collections.singletonList(
                testClasses()))), Collections::emptyList);
        final String lending = "io.github.fiftieshousewife.airgap.testbench.explore.lending.";
        final Fault fault = new Fault("Validation errors exist.", Response.Rejected.class.getName(),
                owner + ".checked:58").withFrames(Arrays.asList(owner + ".checked:58", owner + ".reset:51",
                        lending + "AnsweredCreates.made:65", lending + "AnsweredCreates.answer:55",
                        lending + "SmallLending.created:130", lending + "SmallLending.posted:126",
                        lending + "SmallLending.handled:104", lending + "SmallLending.answer:86"));
        assertThat(rules.apply(fault, new LinkedHashSet<>(Arrays.asList("key", "newPassword"))).stream()
                .map(rule -> String.format(Locale.ROOT, "%s %s %s", rule.getFieldPath(), rule.getKeyword(),
                        rule.getOnlyWhen() == null ? "" : rule.getOnlyWhen().shown())))
                .noneMatch(rule -> rule.contains("notTaken"));
    }
}
