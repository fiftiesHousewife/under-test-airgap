package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// The values the code nearest a failure in the small lending API's templates turns a named value into an enum by
class TemplatesCodeValuesTest {

    // A method the frames passed looks the value up in an enum's constants by their ids: the ids, by the name the
    // method's caller read the value by
    @Test
    void readsTheIdsAMethodTheFramesPassedLooksAValueUpAmong() throws URISyntaxException {
        assertThat(inTemplates("type", "lambda$typeOf$1:57", "typeOf:56", "create:44"))
                .containsEntry("type", Arrays.asList("0", "2"));
    }

    // The method thrown in takes an enum's constant at the place a value names: each place
    @Test
    void readsThePlacesOfAnEnumsConstantsAMethodTakesOneAtByAValue() throws URISyntaxException {
        assertThat(inTemplates("entity", "create:45")).containsEntry("entity", Arrays.asList("0", "1"));
    }

    // The small lending API's templates, thrown at the first frame and called through the rest
    private static Map<String, List<String>> inTemplates(final String name, final String... frames)
            throws URISyntaxException {
        return thrownIn(Arrays.stream(frames).map(frame -> "io.github.fiftieshousewife.airgap.localstart.explore"
                + ".lending.Templates." + frame).collect(Collectors.toList()), name);
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static Map<String, List<String>> thrownIn(final List<String> frames, final String name)
            throws URISyntaxException {
        final File classes = new File(TemplatesCodeValuesTest.class.getProtectionDomain().getCodeSource().getLocation()
                .toURI());
        final List<ThrownAt> thrown = frames.stream().map(ThrownAt::of).collect(Collectors.toList());
        return new CodeValues(new ClassPathFiles(Collections.singletonList(classes))).near(thrown.get(0),
                thrown.subList(1, thrown.size()), Collections.singleton(name));
    }
}
