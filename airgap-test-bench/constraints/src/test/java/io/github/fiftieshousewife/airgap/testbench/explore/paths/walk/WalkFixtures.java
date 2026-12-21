package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Handler;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Libraries;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.Type;

public final class WalkFixtures {

    static final Libraries LIBRARIES = Libraries.of(WalkFixtures.class.getClassLoader());
    static final String FIXTURES = Type.getInternalName(Handler.class).replace("Handler", "");

    private WalkFixtures() {
    }

    public static Walker walker() {
        return Read.WALKER;
    }

    /** @return a walker of its own given the fixtures' classes, going as far as the limits */
    public static Walker limited(final Limits limits) {
        final Walker walker = new Walker(WalkFixtures::bytesOf, classNames(), LIBRARIES);
        walker.limitedBy(limits);
        return walker;
    }

    /** @return a walker given the fixtures' classes in the reverse of the order {@link #walker()} is given them */
    public static Walker reversed() {
        final List<String> names = classNames();
        Collections.reverse(names);
        return new Walker(WalkFixtures::bytesOf, names, LIBRARIES);
    }

    static List<PathTo> paths(final Class<?> type, final String name, final String descriptor) {
        return walker().paths(Type.getInternalName(type), name, descriptor);
    }

    static String described(final PathTo p) {
        return p.getSite() + "  IF " + p.getConditions().stream()
                .map(String::valueOf)
                .collect(Collectors.joining(" & "));
    }

    private static List<String> classNames() {
        try (Stream<Path> files = Files.walk(folder())) {
            return files.map(f -> folder().relativize(f).toString().replace('\\', '/'))
                    .filter(f -> f.endsWith(".class"))
                    .sorted()
                    .map(f -> FIXTURES + f.substring(0, f.length() - ".class".length()))
                    .collect(Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path folder() {
        try {
            return Paths.get(Handler.class.getResource("Handler.class").toURI()).getParent();
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Optional<byte[]> bytesOf(final String path) {
        if (!path.startsWith(FIXTURES)) {
            return Optional.empty();
        }
        try {
            final Path file = folder().resolve(path.substring(FIXTURES.length()));
            return Files.exists(file) ? Optional.of(Files.readAllBytes(file)) : Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Read once, on first use
    private static final class Read {
        static final Walker WALKER = new Walker(WalkFixtures::bytesOf, classNames(), LIBRARIES);
    }
}
