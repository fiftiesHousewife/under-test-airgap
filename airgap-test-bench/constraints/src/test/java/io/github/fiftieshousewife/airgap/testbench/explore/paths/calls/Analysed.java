package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.classes.Hierarchy;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.analysis.AnalyzerException;

/** The paths the analysis finds in a fixture's method, reading only the fixtures' own classes. */
public final class Analysed {

    private static final String FIXTURES = "io/github/fiftieshousewife/airgap/testbench/explore/paths/fixture/";

    private Analysed() {
    }

    /**
     * @return the fixtures' classes, read from the test class path
     */
    public static ClassFiles fixtureClasses() {
        return new ClassFiles(Analysed::bytesOf);
    }

    private static Optional<byte[]> bytesOf(final String path) {
        if (!path.startsWith(FIXTURES)) {
            return Optional.empty();
        }
        try (InputStream in = Analysed.class.getClassLoader().getResourceAsStream(path)) {
            return in == null ? Optional.empty() : Optional.of(in.readAllBytes());
        } catch (IOException unreadable) {
            return Optional.empty();
        }
    }

    static List<String> pathsOf(final Class<?> type, final String name, final String descriptor)
            throws AnalyzerException {
        return pathsTo(type, name, descriptor).stream()
                .map(Analysed::withoutLine)
                .collect(Collectors.toList());
    }

    /**
     * @param type a fixture
     * @param name the name of the method the analysis starts from
     * @param descriptor the method's parameter and return types, which tell overloads apart
     * @return the ways to each error site the method reaches
     * @throws AnalyzerException if a method's bytecode can't be analysed
     */
    public static List<PathTo> pathsTo(final Class<?> type, final String name, final String descriptor)
            throws AnalyzerException {
        final ClassFiles classes = new ClassFiles(Analysed::bytesOf);
        final List<String> names = Stream.concat(Stream.of(type), Stream.of(type.getDeclaredClasses()))
                .map(Type::getInternalName)
                .collect(Collectors.toList());
        final Summaries summaries = new Summaries(classes, Hierarchy.of(classes, names));
        return summaries.of(Type.getInternalName(type), name, descriptor).getPaths();
    }

    private static String withoutLine(final PathTo path) {
        final String where = path.getSite().getWhere();
        return String.format(Locale.ROOT, "%s: %s %s if %s", where.substring(0, where.lastIndexOf(':')),
                path.getSite().getFailure(), path.getSite().code(), path.getConditions());
    }
}
