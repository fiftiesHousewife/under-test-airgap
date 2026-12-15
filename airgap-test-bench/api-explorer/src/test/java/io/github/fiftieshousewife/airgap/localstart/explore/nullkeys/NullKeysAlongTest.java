package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.hooks.Hooks;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.embedded.Assembling;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// The names a null value was read by, followed down the frames from the fixture's code that passes it on: to the line
// that passed it, past the JDK's frames, to the annotation that binds it, and into a helper that read it
class NullKeysAlongTest {

    private static final String LENDING = "io.github.fiftieshousewife.airgap.localstart.explore.lending.";

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture"
            + ".passing.Passing.";

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static Map<String, String> keysAlong(final String... frames) throws URISyntaxException {
        final File own = new File(NullKeysAlongTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        final File fixtures = new File(Assembling.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return new NullKeys(new ClassFiles(new ClassPathFiles(Arrays.asList(own, fixtures))))
                .along(Arrays.stream(frames).map(frame -> frame.startsWith("java.") || frame.startsWith("io.") ? frame
                                : FIXTURE + frame)
                        .map(ThrownAt::of).collect(Collectors.toList()), null);
    }

    @Test
    void readsTheNameAValueWasReadByWhereTheCallerPassedIt() throws URISyntaxException {
        assertThat(keysAlong("assembled:23", "hook:19")).containsExactly(entry("config", "string"));
    }

    @Test
    void readsAMapAGetterReturnsAsAnObject() throws URISyntaxException {
        assertThat(keysAlong(Hooks.class.getName() + ".assembled:58", Hooks.class.getName() + ".create:41",
                LENDING + "AnsweredCreates.answer:43", SmallLending.class.getName() + ".created:114"))
                .containsExactly(entry("config", "object"));
    }

    @Test
    void readsTheNameOfAValueALambdaCapturedWhereItsMethodWasPassedIt() throws URISyntaxException {
        assertThat(keysAlong("lambda$typeOf$0:31", "java.util.Optional.map:260", "typeOf:31", "template:27"))
                .containsExactly(entry("typeId", "integer"));
    }

    @Test
    void readsTheNameOfAValueAMethodOfTheJdkWasPassed() throws URISyntaxException {
        assertThat(keysAlong("java.lang.Enum.valueOf:291", "java.util.concurrent.TimeUnit.valueOf:75", "unit:35"))
                .containsExactly(entry("unit", "string"));
    }

    @Test
    void readsTheNameTheAnnotationOfAParameterTheFrameworkPassedBindsItTo() throws URISyntaxException {
        assertThat(keysAlong("report:39")).containsExactly(entry("creditBureauId", "integer"));
    }

    @Test
    void readsNoNameWhereTheCallerIsNotTheApplications() throws URISyntaxException {
        assertThat(keysAlong("assembled:23", "java.lang.reflect.Method.invoke:580")).isEmpty();
    }

    @Test
    void readsTheNameAHelperPassedNoNameReadItsReturnedValueBy() throws URISyntaxException {
        assertThat(keysAlong("language:44")).containsExactly(entry("locale", "string"));
    }

    @Test
    void readsTheNameOfTheFieldAGetterOfARequestObjectReads() throws URISyntaxException {
        assertThat(keysAlong("assembled:23", "hookFromRequest:57")).containsExactly(entry("config", "string"));
    }

    @Test
    void readsNoNameFromAGetterOfNoField() throws URISyntaxException {
        assertThat(keysAlong("assembled:23", "hookFromElement:61")).isEmpty();
    }

    @Test
    void followsAParameterPassedToAMethodWhoseFrameWasLeftOut() throws URISyntaxException {
        assertThat(keysAlong("unitOf:69", "unitNamed:65")).containsExactly(entry("unit", "string"));
    }

    @Test
    void followsTheValueALambdaCapturedWhereItReadTheStreamsElementFirst() throws URISyntaxException {
        assertThat(keysAlong("lambda$unitWithOrdinal$0:77", "unitWithOrdinal:77", "unitFrom:73"))
                .containsExactly(entry("ordinal", "integer"));
    }
}
