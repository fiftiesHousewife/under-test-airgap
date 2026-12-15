package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import static org.assertj.core.api.Assertions.assertThat;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// The columns of an entity's embedded object a null value was, followed down the frames from the fixture's code
class NullEmbeddedTest {

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture"
            + ".embedded.Assembling.";

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static Optional<EmbeddedColumns> along(final String... frames) throws URISyntaxException {
        final File classes = new File(NullEmbeddedTest.class.getProtectionDomain().getCodeSource().getLocation()
                .toURI());
        return new NullEmbedded(new ClassFiles(new ClassPathFiles(Collections.singletonList(classes))))
                .along(Arrays.stream(frames).map(frame -> FIXTURE + frame).map(ThrownAt::of)
                        .collect(Collectors.toList()));
    }

    @Test
    void readsTheEmbeddedObjectsColumnsWhereTheCallerPassedIt() throws URISyntaxException {
        assertThat(along("applicable:16", "assemble:12")).contains(new EmbeddedColumns("m_product_terms",
                Arrays.asList("pre_closure_penal_applicable", "penalType")));
    }

    @Test
    void readsTheEmbeddedObjectAGetterOnTheSameLineReturned() throws URISyntaxException {
        assertThat(along("inline:20")).map(EmbeddedColumns::getTable).contains("m_product_terms");
    }

    @Test
    void readsNoneForAFieldThatIsntEmbedded() throws URISyntaxException {
        assertThat(along("term:24")).isEmpty();
    }
}
