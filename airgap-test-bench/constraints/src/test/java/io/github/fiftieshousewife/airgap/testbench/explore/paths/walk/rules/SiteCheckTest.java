package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Ordered;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class SiteCheckTest {

    private static final SiteCheck ORDERED = new SiteCheck(new RuleReading(WalkFixtures.walker())
            .of(WalkFixtures.walker().paths(Type.getInternalName(Ordered.class), "create", "(Ljava/lang/String;)V"))
            .stream()
            .map(Rule::getSite)
            .collect(Collectors.toList()));

    private static List<String> framesOf(final Consumer<String> handler, final String body) {
        try {
            handler.accept(body);
        } catch (RuntimeException e) {
            return Arrays.stream(e.getStackTrace())
                    .map(f -> f.getClassName() + "." + f.getMethodName() + ":" + f.getLineNumber())
                    .filter(f -> !f.startsWith("java.") && !f.startsWith("jdk."))
                    .collect(Collectors.toList());
        }
        throw new AssertionError("the handler threw nothing");
    }

    @Test
    @DisplayName("A frame is written as a site is, with the class's simple name")
    void writesAFrameAsASite() {
        assertAll(
                () -> assertThat(SiteCheck.simple("a.b.Loans.create:21")).isEqualTo("Loans.create:21"),
                () -> assertThat(SiteCheck.simple("a.b.Mappings$Helper.checkReasons:90"))
                        .isEqualTo("Mappings$Helper.checkReasons:90"),
                () -> assertThat(SiteCheck.simple("a.Loans.lambda$create$0:19")).isEqualTo("Loans.lambda$create$0:19"));
    }

    @Test
    @DisplayName("A check's exception, a null use's and a library's parse failure each reach a rule's site")
    void matchesEachExceptionToItsRulesSite() {
        final Ordered ordered = new Ordered();
        assertAll(
                () -> assertThat(ORDERED.siteOf(framesOf(ordered::create, "{\"a\":1}"))).isPresent(),
                () -> assertThat(ORDERED.siteOf(framesOf(ordered::create, "{}"))).isPresent(),
                () -> assertThat(ORDERED.siteOf(framesOf(ordered::create, "{\"a\":2,\"b\":1,\"c\":\"x\"}")))
                        .isPresent());
    }

    @Test
    @DisplayName("An exception caused by the database refusing a row is the database's rule, not a defect")
    void reportsTheDatabasesRefusalApart() {
        assertThat(ORDERED.checked("a.PlatformDataIntegrityException", Collections.singletonList("org.h2.Index.add:5"),
                Collections.singletonList("org.h2.jdbc.JdbcSQLIntegrityConstraintViolationException: Unique index")))
                .startsWith("a.PlatformDataIntegrityException from the database, a rule on its rows: ");
    }

    @Test
    @DisplayName("An exception at no rule's site is a defect in path reading, shown with its frames")
    void reportsAnExceptionAtNoRulesSite() {
        final List<String> frames = framesOf(new Ordered.PassedOn()::create, "{\"principal\":-1}");
        assertThat(ORDERED.checked("java.lang.IllegalArgumentException", frames, Collections.emptyList()))
                .startsWith("java.lang.IllegalArgumentException at no rule's site, a defect in path reading: ")
                .contains("Ordered$PassedOn.create:");
    }
}
