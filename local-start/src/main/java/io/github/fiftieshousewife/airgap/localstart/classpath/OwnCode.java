package io.github.fiftieshousewife.airgap.localstart.classpath;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.net.URISyntaxException;
import java.security.CodeSource;

/**
 * The class path of the loop's own code, for the programs it starts in JVMs of their own (the answers' generator, the
 * Postgres server): the jar or folder it came from, and the shared code's, which a plugin's jar holds too but the
 * repo's own builds keep apart.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own classes' location, from the JVM")
public final class OwnCode {

    private static final String UNKNOWN = "airgap: can't tell where the local-start loop's own code is";

    private OwnCode() {
    }

    /** @return the class path, one entry, or two in the repo's own builds */
    public static String classPath() {
        final String loop = codeOf(OwnCode.class);
        final String shared = codeOf(JsonWriting.class);
        return loop.equals(shared) ? loop : loop + File.pathSeparator + shared;
    }

    private static String codeOf(final Class<?> type) {
        final CodeSource source = type.getProtectionDomain().getCodeSource();
        if (source == null) {
            throw new IllegalStateException(UNKNOWN);
        }
        try {
            return new File(source.getLocation().toURI()).getAbsolutePath();
        } catch (URISyntaxException | IllegalArgumentException unknown) {
            throw new IllegalStateException(UNKNOWN, unknown);
        }
    }
}
