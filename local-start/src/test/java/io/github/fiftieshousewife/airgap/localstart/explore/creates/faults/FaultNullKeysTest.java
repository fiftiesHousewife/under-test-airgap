package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A NullPointerException whose message is a name alone, as Objects.requireNonNull(locale, "locale") throws it, names
// the value that was null, if the application's own line holds that name; not the name of a JDK method's parameter, as
// DateTimeFormatter's parse names its text
@SuppressFBWarnings(value = {"DCN_NULLPOINTER_EXCEPTION", "PATH_TRAVERSAL_IN"},
        justification = "The null-pointer exception is the test's own, caught for its frames as the agent keeps them; "
                + "the classes are read from the test's own class folder")
class FaultNullKeysTest {

    private static final FaultNullKeys KEYS = new FaultNullKeys(Collections.emptyList());

    @Test
    void namesTheValueANullPointerExceptionsMessageIsTheNameOf() {
        assertAll(
                () -> assertThat(KEYS.apply(new Fault("locale", "java.lang.NullPointerException", null)))
                        .containsExactly(Map.entry("locale", "string")),
                () -> assertThat(KEYS.apply(new Fault("Cannot invoke \"String.trim()\" because \"x\" is null",
                        "java.lang.NullPointerException", null))).isEmpty(),
                () -> assertThat(KEYS.apply(new Fault("locale", "java.lang.IllegalStateException", null))).isEmpty());
    }

    @Test
    void namesTheValueOnlyWhereTheApplicationsLineHoldsTheName() throws URISyntaxException {
        final FaultNullKeys keys = new FaultNullKeys(Collections.singletonList(new File(FaultNullKeysTest.class
                .getProtectionDomain().getCodeSource().getLocation().toURI())));

        assertAll(
                () -> assertThat(keys.apply(faultOf(NullChecks::startOf))).doesNotContainKey("text"),
                () -> assertThat(keys.apply(faultOf(NullChecks::localeOf))).containsKey("locale"),
                () -> assertThat(keys.apply(faultOf(NullChecks::formatterOf))).containsKey("locale"));
    }

    // The fault as the agent keeps it: thrown at the JDK's frame, its frames the application's alone
    private static Fault faultOf(final Consumer<Map<String, String>> check) {
        try {
            check.accept(Collections.emptyMap());
        } catch (NullPointerException thrown) {
            final List<String> frames = Arrays.stream(thrown.getStackTrace())
                    .filter(frame -> !frame.getClassName().startsWith("java.")).limit(2)
                    .map(frame -> frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber())
                    .collect(Collectors.toList());
            final StackTraceElement at = thrown.getStackTrace()[0];
            return new Fault(thrown.getMessage(), NullPointerException.class.getName(), at.getClassName() + "."
                    + at.getMethodName() + ":" + at.getLineNumber()).withFrames(frames);
        }
        throw new IllegalStateException("The check didn't throw");
    }
}
