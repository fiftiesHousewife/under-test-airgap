package io.github.fiftieshousewife.airgap.localstart.explore.entities;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import java.io.File;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.List;
import org.objectweb.asm.tree.ClassNode;

// The test classes' own folder, read as an application's class path, and the fixtures' classes in it
final class TestClasses {

    static final String FIXTURES = "io/github/fiftieshousewife/airgap/localstart/explore/guards/fixture/";

    private TestClasses() {
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The test classes' own folder")
    static List<File> folder() throws URISyntaxException {
        return Collections.singletonList(new File(TestClasses.class.getProtectionDomain().getCodeSource()
                .getLocation().toURI()));
    }

    static ClassFiles classes() throws URISyntaxException {
        return new ClassFiles(new ClassPathFiles(folder()));
    }

    static ClassNode fixture(final String name) throws URISyntaxException {
        return classes().named(FIXTURES + name).orElseThrow(IllegalStateException::new);
    }
}
