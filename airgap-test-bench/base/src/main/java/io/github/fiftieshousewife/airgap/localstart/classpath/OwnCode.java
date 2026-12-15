package io.github.fiftieshousewife.airgap.localstart.classpath;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The class path of the loop's own code, for the programs it starts in JVMs of their own (the answers' generator, the
 * Postgres server): each folder or jar that holds the loop's packages or the shared code's. A plugin's jar holds them
 * all; the repo's own builds keep each module's classes and resources in folders of their own.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own classes' location, from the JVM")
public final class OwnCode {

    private static final String UNKNOWN = "airgap: can't tell where the local-start loop's own code is";
    private static final String[] PACKAGES = {"io/github/fiftieshousewife/airgap/localstart/",
        "io/github/fiftieshousewife/airgap/shared/"};

    private OwnCode() {
    }

    /** @return the folders and jars, joined as a class path */
    public static String classPath() {
        final Set<String> roots = new LinkedHashSet<>();
        for (final String name : PACKAGES) {
            roots.addAll(rootsHolding(name));
        }
        if (roots.isEmpty()) {
            throw new IllegalStateException(UNKNOWN);
        }
        return String.join(File.pathSeparator, roots);
    }

    private static Set<String> rootsHolding(final String name) {
        final Set<String> roots = new LinkedHashSet<>();
        try {
            for (final URL found : Collections.list(OwnCode.class.getClassLoader().getResources(name))) {
                roots.add(rootOf(found, name));
            }
        } catch (IOException | IllegalArgumentException unknown) {
            throw new IllegalStateException(UNKNOWN, unknown);
        }
        return roots;
    }

    // A package's folder in a jar ("jar:file:/x.jar!/a/b/") is the jar; in a folder ("file:/classes/a/b/"), the folder
    static String rootOf(final URL found, final String name) {
        final String text = found.toString();
        final String root = text.startsWith("jar:") ? text.substring(4, text.indexOf("!/"))
                : text.substring(0, text.length() - name.length());
        return new File(URI.create(root)).getAbsolutePath();
    }
}
