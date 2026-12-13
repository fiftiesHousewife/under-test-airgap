package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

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
     * @return each name, longest path first, with the JSON type of what the call made on its value returns: boolean,
     *     integer, number or string; none if the frame's class or method isn't found. The name of an object another
     *     value at the line was read from is left out, as it is no field of its own
     */
    public Map<String, String> at(final ThrownAt thrownAt) {
        final Map<String, String> keys = new TreeMap<>(Comparator.comparingInt(NullKeys::depth).reversed()
                .thenComparing(Comparator.naturalOrder()));
        classFiles.named(thrownAt.getClassName().replace('.', '/')).ifPresent(node -> node.methods.stream()
                .filter(method -> method.name.equals(thrownAt.getMethod()))
                .forEach(method -> new ValueSources(node.name, method, new Called(classFiles, 0))
                        .keysAt(thrownAt.getLine()).forEach(keys::putIfAbsent)));
        keys.keySet().removeIf(key -> keys.keySet().stream().anyMatch(other -> other.startsWith(key + ".")));
        return keys;
    }

    /**
     * @param frames the frames of the exception, the one it was thrown at first, as the agent keeps them
     * @return the names, as {@link #at} gives them, of the first frame in the application's own classes that reads one,
     *     following a value its method was passed to where the caller passed it, or to the annotation that names it in
     *     a request; none if no frame reads one
     */
    public Map<String, String> along(final List<ThrownAt> frames) {
        final Map<String, String> thrown = frames.isEmpty() ? Collections.emptyMap() : at(frames.get(0));
        return thrown.isEmpty() ? new FrameWalk(classFiles).along(frames) : thrown;
    }

    private static int depth(final String path) {
        return path.split("\\.").length;
    }
}
