package io.github.fiftieshousewife.airgap.localstart.explore.referencedata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.ClassNode;

// The values a parameter is looked up among in an enum's constants, read from the column the lookup compares
class CodeReferenceDataTest {

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    private static Map<Integer, List<String>> lookedUp(final String method) throws URISyntaxException {
        final File folder = new File(CodeReferenceDataTest.class.getProtectionDomain().getCodeSource().getLocation()
                .toURI());
        final ClassFiles classes = new ClassFiles(new ClassPathFiles(Collections.singletonList(folder)));
        final ClassNode owner = classes.named(Deliveries.class.getName().replace('.', '/')).orElseThrow(
                IllegalStateException::new);
        return CodeReferenceData.byParameter(classes, owner, owner.methods.stream()
                .filter(each -> each.name.equals(method)).findFirst().orElseThrow(IllegalStateException::new));
    }

    @Test
    void readsTheColumnALookupComparesWithAParameterInEachConstant() throws URISyntaxException {
        assertAll(
                () -> assertThat(lookedUp("byId")).containsOnlyKeys(1).containsEntry(1, Arrays.asList("1", "4",
                        "300")),
                () -> assertThat(lookedUp("byCode")).containsEntry(0, Arrays.asList("P", "C", "S")));
    }

    @Test
    void readsNothingWhenTheLookupComparesWithAValueTheMethodWasNotPassed() throws URISyntaxException {
        assertThat(lookedUp("byFallback")).isEmpty();
    }
}
