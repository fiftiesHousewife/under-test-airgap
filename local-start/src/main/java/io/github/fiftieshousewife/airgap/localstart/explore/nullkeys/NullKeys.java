package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Reads, from the application's class files without loading them, the names of a request's values that a frame's line
 * used: each value the line calls a method on is followed back to the calls that made it, through the locals it was
 * kept in, and the text each call was passed is its name, a nested one a path, as
 * {@code json.getAsJsonObject("terms").getAsJsonPrimitive("rate")} gives terms.rate. A NullPointerException thrown at
 * the line means the request left out one of these.
 */
public final class NullKeys {

    private final ClassFiles classFiles;

    /** @param classFiles the application's class files */
    public NullKeys(final ClassFiles classFiles) {
        this.classFiles = classFiles;
    }

    /**
     * @param thrownAt the frame the exception was thrown at
     * @return the names, longest path first; none if its class or method isn't found
     */
    public List<String> at(final ThrownAt thrownAt) {
        return classFiles.named(thrownAt.getClassName().replace('.', '/'))
                .map(node -> node.methods.stream().filter(method -> method.name.equals(thrownAt.getMethod()))
                        .flatMap(method -> new ValueSources(node.name, method).keysAt(thrownAt.getLine()).stream())
                        .distinct().sorted(Comparator.comparingInt(NullKeys::depth).reversed())
                        .collect(Collectors.toList()))
                .orElse(Collections.emptyList());
    }

    private static int depth(final String path) {
        return path.split("\\.").length;
    }
}
