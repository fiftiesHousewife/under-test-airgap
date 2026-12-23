package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import io.github.fiftieshousewife.airgap.testbench.classpath.ProgramCommand;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.ResourceMethods;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.HandlerMethod;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.web.RegisteredRoute;
import io.github.fiftieshousewife.airgap.testbench.web.RouteHandlers;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Value;

/**
 * The application the test bench keeps running: the SQL record, beside which the agent writes its other records, the
 * API document the loop saved, and the class path the application started with, its own code being each folder and
 * jar in the project's folder, as its build made them.
 */
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class KeptApplication {

    private final File sqlRecord;
    private final File apiDocument;
    private final List<File> entries;
    private final List<File> own;

    // As the loop's running.json holds it
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The files running.json in the loop names")
    static KeptApplication in(final File loop, final File project) throws IOException {
        final Object running = JsonText.parse(new String(Files.readAllBytes(new File(loop, "running.json").toPath()),
                StandardCharsets.UTF_8));
        final Map<?, ?> read = Values.object(running, "running.json");
        return of(Running.builder()
                .record(new File(Values.text(read, "record", "")))
                .document(new File(Values.text(read, "api_document", "")))
                .start(Values.texts(read, "start"))
                .project(project)
                .build());
    }

    /**
     * @param running the application as it was started
     * @return the application, its own code its class path's entries inside the project; none with no project
     */
    public static KeptApplication of(final Running running) {
        final List<File> entries = ProgramCommand.classPath(running.getStart());
        final Optional<Path> inside = Optional.ofNullable(running.getProject()).map(KeptApplication::real);
        return new KeptApplication(running.getRecord(), running.getDocument(), entries, entries.stream()
                .filter(entry -> inside.filter(real(entry)::startsWith).isPresent())
                .collect(Collectors.toList()));
    }

    /** The application as it was started: its SQL record, its saved API document, its command and its project. */
    @Value
    @Builder
    public static class Running {
        File record;
        File document;
        List<String> start;
        File project;
    }

    // The file's path with links followed, as the project may be reached through one; as written where it is missing
    private static Path real(final File file) {
        final Path path = file.getAbsoluteFile().toPath().normalize();
        try {
            return path.toRealPath();
        } catch (final IOException e) {
            return path;
        }
    }

    File record() {
        return sqlRecord;
    }

    // The folder of the agent's report, the SQL record and the other records beside it
    File folder() {
        return sqlRecord.getAbsoluteFile().getParentFile();
    }

    File document() {
        return apiDocument;
    }

    // The application's own folders and jars, separated by spaces, as path reading takes them
    String folders() {
        return own.stream()
                .map(File::getAbsolutePath)
                .collect(Collectors.joining(" "));
    }

    // The application's classes and libraries, over the JDK's own, as the application loads them
    @SuppressFBWarnings(value = "DP_CREATE_CLASSLOADER_INSIDE_DO_PRIVILEGED", justification = "No security manager")
    URLClassLoader loader() throws MalformedURLException {
        final List<URL> urls = new ArrayList<>();
        for (final File entry : entries) {
            urls.add(entry.toURI().toURL());
        }
        return new URLClassLoader(urls.toArray(new URL[0]), ClassLoader.getSystemClassLoader().getParent());
    }

    // The create's handler, as path reading reads it, in the class loader given
    HandlerCall call(final CreateDocument create, final URL base, final ClassLoader loader) throws IOException {
        final ClassFiles classes = new ClassFiles(new ClassPathFiles(entries));
        final String handler = handler(create.operation().key(), base, classes);
        final HandlerMethod method = HandlerMethod.of(classes, handler)
                .orElseThrow(() -> new IOException(String.format(Locale.ROOT, "%s isn't on the class path", handler)));
        return HandlerCall.builder()
                .app(loader)
                .document(apiDocument.getPath())
                .endpoint(create.path())
                .owner(method.getOwner())
                .method(method.getName())
                .descriptor(method.getDescriptor())
                .build();
    }

    // The handler the routes file holds for the route, its routes read under the application's base address; else
    // the JAX-RS resource method in the application's own classes that serves it, as the agent lists no such route
    private String handler(final String route, final URL base, final ClassFiles classes) throws IOException {
        final File routes = new File(folder(), "calls-routes.jsonl");
        final Optional<String> recorded = RouteHandlers.of(RegisteredRoute.read(routes, Urls.root(base))).of(route);
        if (recorded.isPresent()) {
            return recorded.get();
        }
        return ResourceMethods.handler(new ClassPathFiles(own), classes, route)
                .orElseThrow(() -> new IOException(String.format(Locale.ROOT, "no handler is found for %s", route)));
    }
}
