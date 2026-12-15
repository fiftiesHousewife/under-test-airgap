package io.github.fiftieshousewife.airgap.localstart.classpath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

// The loop's own code is each folder or jar holding its packages or the shared code's
@SuppressFBWarnings(value = {"PATH_TRAVERSAL_IN", "DMI_HARDCODED_ABSOLUTE_FILENAME"},
        justification = "The test's own class path, and made-up places a package's root is read from")
class OwnCodeTest {

    private static final String NAME = "io/github/fiftieshousewife/airgap/localstart/";

    @Test
    void findsTheFolderOfEachModuleAndTheSharedCode() {
        final String sharedJar = new File(JsonWriting.class.getProtectionDomain().getCodeSource().getLocation()
                .getPath()).getAbsolutePath();
        assertThat(Arrays.asList(OwnCode.classPath().split(File.pathSeparator))).contains(sharedJar);
    }

    @Test
    void readsTheRootOfAPackageInAJarAndInAFolder() throws MalformedURLException {
        assertAll(
                () -> assertThat(OwnCode.rootOf(URI.create("jar:file:/plugins/airgap.jar!/" + NAME).toURL(), NAME))
                        .isEqualTo(new File("/plugins/airgap.jar").getAbsolutePath()),
                () -> assertThat(OwnCode.rootOf(URI.create("file:/build/classes/java/main/" + NAME).toURL(), NAME))
                        .isEqualTo(new File("/build/classes/java/main").getAbsolutePath()));
    }
}
