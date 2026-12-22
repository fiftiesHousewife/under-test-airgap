package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JvmStateTest {

    private static final JvmState FRENCH = new JvmState(settings(), Collections.singletonMap("user.language", "fr"),
            Collections.singleton("app.token"));

    private static Map<String, String> settings() {
        final Map<String, String> s = new HashMap<>();
        s.put("locale", "fr-FR");
        s.put("formatLocale", "de-DE");
        s.put("timeZone", "Europe/Paris");
        return s;
    }

    private static Term call(final String owner, final String name, final Term... arguments) {
        return CallTo.builder()
                .owner(owner)
                .name(name)
                .descriptor("()V")
                .arguments(Arrays.asList(arguments))
                .build();
    }

    private static String applied(final JvmState state, final Term read) {
        return String.valueOf(state.applied(new Condition("!=", read, new Const(null))).getLeft());
    }

    @Test
    @DisplayName("Each read of a setting is put in place by the application's value, built as the judge can run it")
    void putsTheApplicationsSettingsInPlace() {
        assertAll(
                () -> assertThat(applied(FRENCH, call("java/util/Locale", "getDefault")))
                        .isEqualTo("Locale.forLanguageTag(\"fr-FR\")"),
                () -> assertThat(applied(FRENCH, call("java/util/Locale", "getDefault",
                        new StaticRead("java/util/Locale$Category", "FORMAT"))))
                        .isEqualTo("Locale.forLanguageTag(\"de-DE\")"),
                () -> assertThat(applied(FRENCH, call("java/time/ZoneId", "systemDefault")))
                        .isEqualTo("ZoneId.of(\"Europe/Paris\")"),
                () -> assertThat(applied(FRENCH, call("java/lang/System", "getProperty", new Const("user.language"))))
                        .isEqualTo("\"fr\""));
    }

    @Test
    @DisplayName("A setting not recorded, a hidden property, any property where none were recorded, and the"
            + " environment become unknown; a property not set is null, or the default given")
    void leavesWhatIsNotRecordedUnknown() {
        assertAll(
                () -> assertThat(applied(JvmState.unknown(), call("java/util/Locale", "getDefault")))
                        .startsWith("?"),
                () -> assertThat(applied(FRENCH, call("java/nio/charset/Charset", "defaultCharset"))).startsWith("?"),
                () -> assertThat(applied(FRENCH, call("java/lang/System", "getProperty", new Const("x"))))
                        .isEqualTo("null"),
                () -> assertThat(applied(FRENCH, call("java/lang/System", "getProperty", new Const("x"),
                        new Const("given")))).isEqualTo("\"given\""),
                () -> assertThat(applied(FRENCH, call("java/lang/System", "getProperty", new Const("app.token"))))
                        .startsWith("?"),
                () -> assertThat(applied(JvmState.unknown(), call("java/lang/System", "getProperty", new Const("x"),
                        new Const("given")))).startsWith("?"),
                () -> assertThat(applied(FRENCH, call("java/lang/Boolean", "getBoolean", new Const("x"))))
                        .startsWith("?"),
                () -> assertThat(applied(FRENCH, call("java/time/LocalDate", "now"))).startsWith("?"),
                () -> assertThat(applied(FRENCH, call("java/lang/System", "getenv", new Const("HOME"))))
                        .startsWith("?"));
    }
}
