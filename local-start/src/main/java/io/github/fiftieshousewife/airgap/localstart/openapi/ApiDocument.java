package io.github.fiftieshousewife.airgap.localstart.openapi;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * An application's API document, OpenAPI 3 or Swagger 2, in JSON, read for each operation it describes. Paths are
 * taken from the first server whose address is a path on this application, or Swagger 2's basePath; a server on another
 * host is never used. Each address holds its path's parameters in braces, escaped, as a URI can't hold them (see
 * Urls#shown). HEAD, OPTIONS and TRACE are left out, and PATCH, which the JDK's HTTP client can't send.
 * {@code SERVED_AT} holds the addresses an application commonly serves its document at, below its root.
 */
public final class ApiDocument {

    public static final List<String> SERVED_AT = Collections.unmodifiableList(Arrays.asList("/v3/api-docs",
            "/openapi.json", "/swagger.json", "/v2/api-docs", "/api-docs", "/swagger/v1/swagger.json"));
    private static final Map<String, String> METHODS = new LinkedHashMap<>();
    private static final List<String> SERVED_FROM = Arrays.asList("static/", "public/", "META-INF/resources/",
            "resources/");

    static {
        Arrays.asList("GET", "POST", "PUT", "DELETE").forEach(method -> METHODS.put(
                method.toLowerCase(Locale.ROOT), method));
    }

    private ApiDocument() {
    }

    // The method as HTTP names it, of one the document names in lower case
    static String method(final String named) {
        return METHODS.get(named);
    }

    /**
     * @param name a file's path on the class path
     * @return whether it may be an API document the application serves: JSON in a folder Spring Boot serves
     *     from, or named for one
     */
    public static boolean wants(final String name) {
        final String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".json") && (SERVED_FROM.stream().anyMatch(lower::startsWith) || isNamedForOne(lower));
    }

    private static boolean isNamedForOne(final String name) {
        return name.contains("openapi") || name.contains("swagger") || name.contains("api-docs");
    }

    /**
     * @param text a file's or an answer's text
     * @return whether it is an OpenAPI or Swagger document in JSON
     */
    public static boolean isOne(final String text) {
        if (!text.trim().startsWith("{")) {
            return false;
        }
        try {
            final Map<?, ?> document = (Map<?, ?>) JsonText.parse(text);
            return document.containsKey("openapi") || document.containsKey("swagger");
        } catch (IllegalArgumentException notJson) {
            return false;
        }
    }

    /**
     * @param text the document
     * @param base the application's address, which the document's paths are resolved against
     * @return each operation but an upload, in the document's order; in an API that takes JSON, a POST or PUT
     *     given no body sends an empty JSON object
     * @throws MalformedURLException if a path makes an address no URL can hold
     */
    public static List<Operation> operations(final String text, final URL base) throws MalformedURLException {
        final Map<?, ?> document = (Map<?, ?>) JsonText.parse(text);
        final String prefix = pathPrefix(document);
        final Operations reader = new Operations(document);
        final List<Operation> operations = new ArrayList<>();
        for (final Map.Entry<?, ?> path : Nodes.map(document, "paths").entrySet()) {
            final URL url = Urls.onHost(base, prefix + path.getKey());
            METHODS.keySet().stream().filter(method -> path.getValue() instanceof Map
                    && ((Map<?, ?>) path.getValue()).containsKey(method))
                    .filter(method -> !reader.isAnUpload(method, path.getValue()))
                    .forEach(method -> operations.add(reader.of(method, url, path.getValue())));
        }
        return operations.stream().anyMatch(Operation::takesJson)
                ? operations.stream().map(Operation::inAJsonApi).collect(Collectors.toList()) : operations;
    }

    // The first server given as a path, /shop/api, without its last slash; else Swagger 2's basePath
    private static String pathPrefix(final Map<?, ?> document) {
        final String prefix = Nodes.list(document, "servers").stream().map(server -> Nodes.text(server, "url"))
                .filter(url -> url.startsWith("/")).findFirst().orElse(Nodes.text(document, "basePath"));
        return prefix.endsWith("/") ? prefix.substring(0, prefix.length() - 1) : prefix;
    }
}
