package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import io.github.fiftieshousewife.airgap.testbench.classpath.ProgramCommand;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.HandlerMethod;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.web.RegisteredRoute;
import io.github.fiftieshousewife.airgap.testbench.web.RouteHandlers;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// The application the test bench keeps running, as the loop's running.json holds it: the SQL record, beside which
// the agent writes its other records, the API document the loop saved, and the class path the application started
// with, its folders being the application's own classes
final class KeptApplication {

    private final File sqlRecord;
    private final File apiDocument;
    private final List<File> entries;

    private KeptApplication(final File sqlRecord, final File apiDocument, final List<File> entries) {
        this.sqlRecord = sqlRecord;
        this.apiDocument = apiDocument;
        this.entries = entries;
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The files running.json in the loop names")
    static KeptApplication in(final File loop) throws IOException {
        final Object running = JsonText.parse(new String(Files.readAllBytes(new File(loop, "running.json").toPath()),
                StandardCharsets.UTF_8));
        final Map<?, ?> read = Values.object(running, "running.json");
        return new KeptApplication(new File(Values.text(read, "record", "")),
                new File(Values.text(read, "api_document", "")),
                ProgramCommand.classPath(Values.texts(read, "start")));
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

    List<File> classPath() {
        return entries;
    }

    // The folders of the class path, separated by spaces, as path reading takes them
    String folders() {
        return entries.stream()
                .filter(File::isDirectory)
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

    // The handler the routes file holds for the create, its routes read under the application's base address, as path
    // reading reads it, in the class loader given
    HandlerCall call(final CreateDocument create, final URL base, final ClassLoader loader) throws IOException {
        final String route = create.operation().key();
        final String handler = RouteHandlers.of(RegisteredRoute.read(new File(folder(), "calls-routes.jsonl"),
                Urls.root(base))).of(route)
                .orElseThrow(() -> new IOException(String.format(Locale.ROOT, "no handler is recorded for %s", route)));
        final HandlerMethod method = HandlerMethod.of(new ClassFiles(new ClassPathFiles(entries)), handler)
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
}
