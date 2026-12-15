package io.github.fiftieshousewife.airgap.localstart.openapi;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import lombok.Builder;

/**
 * Finds the application's API document: the one the explore settings' {@code openapi} names, an address on the
 * application, from {@code /}, or a file in the project; else the first on its class path; else the first it serves at
 * one of the usual addresses, below the explore settings' base. With none, the application has no operations to call.
 * The document found is kept as a file, if one is named, so the operations a run sent can be read after it.
 */
@Builder
public final class ApiDocuments {

    private final String named;
    private final File project;
    @Builder.Default
    private final List<Resource> onClassPath = Collections.emptyList();
    private final URL base;
    private final Fetch fetch;
    private final File keptAs;

    /** Fetches an address on the application, giving its answer's text if it answered 200, else empty. */
    @FunctionalInterface
    public interface Fetch {
        /**
         * @param url an address on the application
         * @return its answer's text, or empty
         * @throws IOException if it can't be asked
         */
        String text(URL url) throws IOException;
    }

    /**
     * @return each operation the document describes; none if there is no document
     * @throws IOException if the document the settings name can't be read, or isn't one
     */
    public List<Operation> operations() throws IOException {
        final Optional<String> found = named == null || named.isEmpty() ? found() : Optional.of(read(named));
        found.ifPresent(this::keep);
        return found.isPresent() ? ApiDocument.operations(found.get(), base) : Collections.<Operation>emptyList();
    }

    private void keep(final String document) {
        if (keptAs != null) {
            try {
                Files.write(keptAs.toPath(), document.getBytes(StandardCharsets.UTF_8));
            } catch (IOException unwritable) {
                throw new UncheckedIOException(unwritable);
            }
        }
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "A file in the project the settings name")
    private String read(final String name) throws IOException {
        final String text = name.startsWith("/") ? fetch.text(Urls.resolve(base, name))
                : new String(Files.readAllBytes(new File(project, name).toPath()), StandardCharsets.UTF_8);
        if (!ApiDocument.isOne(text)) {
            throw new IOException("explore's openapi names " + name + ", which isn't an OpenAPI or Swagger document"
                    + " in JSON");
        }
        return text;
    }

    private Optional<String> found() throws IOException {
        final Optional<String> kept = onClassPath.stream().map(Resource::getText).filter(ApiDocument::isOne)
                .findFirst();
        if (kept.isPresent()) {
            return kept;
        }
        final String below = base.getPath().endsWith("/") ? base.getPath().substring(0, base.getPath().length() - 1)
                : base.getPath();
        for (final String address : ApiDocument.SERVED_AT) {
            final String text = fetch.text(Urls.resolve(base, below + address));
            if (ApiDocument.isOne(text)) {
                return Optional.of(text);
            }
        }
        return Optional.empty();
    }
}
