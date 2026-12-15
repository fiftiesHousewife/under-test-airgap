package io.github.fiftieshousewife.airgap.localstart.starting;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocuments;
import io.github.fiftieshousewife.airgap.localstart.web.HttpBodies;
import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import lombok.Builder;

/**
 * Keeps the application's API document in the loop's folder once a start kept running is ready, as the explorer does
 * when it runs, so a tool sending the application requests reads the same operations: the document the explore
 * settings name, else the project's, else one on the class path, else one the application serves. {@link #FILE} is
 * the file's name.
 */
@Builder
@SuppressFBWarnings(value = "URLCONNECTION_SSRF_FD",
        justification = "Only the application's own address, from the explore settings, which the loop checks is local")
public final class KeptDocument implements Exerciser {

    public static final String FILE = "api-document.json";

    private final ExploreSettings settings;
    private final File project;
    private final List<Resource> documents;
    private final File folder;

    @Override
    public void run() throws IOException {
        ApiDocuments.builder().named(settings.getOpenapi()).project(project).onClassPath(documents)
                .base(settings.getBase()).fetch(this::text).keptAs(new File(folder, FILE)).build().operations();
    }

    // The text the application responds to a GET of the address with, if 200, sent with the settings' headers
    private String text(final URL url) throws IOException {
        final HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        settings.getHeaders().forEach(connection::setRequestProperty);
        final int status = connection.getResponseCode();
        return status == HttpURLConnection.HTTP_OK ? HttpBodies.read(connection, status) : "";
    }
}
