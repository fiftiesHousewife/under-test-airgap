package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import io.github.fiftieshousewife.airgap.localstart.explore.declared.Declared;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.localstart.explore.validators.CodedChecks;
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The constraints the validators at the frames of the exception a try met put on each field, by its name as the code
 * writes it (see CodedChecks): the methods of its first frames in the application's own packages, those sharing the
 * first three parts of the package of the class it was thrown in, each read once, the nearest first, and not the
 * validator's other methods, which check other requests. None for a fault with no frame.
 */
public final class FaultChecks implements Function<Fault, Map<String, Declared>> {

    private static final int FRAMES = 3;
    private static final int OWN_PARTS = 3;
    private final CodedChecks checks;
    private final Map<String, Map<String, Declared>> byMethod = new HashMap<>();

    /** @param classPath the application's class path */
    public FaultChecks(final List<File> classPath) {
        this.checks = new CodedChecks(new ClassPathFiles(classPath));
    }

    @Override
    public Map<String, Declared> apply(final Fault fault) {
        final Map<String, Declared> found = new LinkedHashMap<>();
        final List<String> frames = framesOf(fault);
        if (!frames.isEmpty()) {
            final String own = ownRoot(classOf(frames.get(0)));
            frames.stream().limit(FRAMES).map(FaultChecks::withoutLine).filter(method -> method.startsWith(own))
                    .distinct().forEach(method -> byMethod.computeIfAbsent(method, ignored -> checks.in(
                            classOf(method), methodOf(method)::equals)).forEach(found::putIfAbsent));
        }
        return found;
    }

    private static List<String> framesOf(final Fault fault) {
        if (fault.getFrames() != null && !fault.getFrames().isEmpty()) {
            return fault.nearFrames();
        }
        return fault.getAt() == null ? Collections.emptyList() : Collections.singletonList(fault.getAt());
    }

    // The class of a frame written as the class, its method and its line, such as a.b.C.validate:72
    static String classOf(final String frame) {
        final String method = frame.contains(":") ? frame.substring(0, frame.lastIndexOf(':')) : frame;
        return method.substring(0, Math.max(0, method.lastIndexOf('.')));
    }

    // The class and method of a frame written as the class, its method and its line, such as a.b.C.validate:72
    private static String withoutLine(final String frame) {
        return frame.contains(":") ? frame.substring(0, frame.lastIndexOf(':')) : frame;
    }

    private static String methodOf(final String method) {
        return method.substring(method.lastIndexOf('.') + 1);
    }

    private static String ownRoot(final String className) {
        final String[] parts = className.split("\\.");
        return parts.length <= OWN_PARTS ? className : String.join(".", Arrays.asList(parts)
                .subList(0, OWN_PARTS)) + ".";
    }
}
