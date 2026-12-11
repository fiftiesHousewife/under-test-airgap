package io.github.fiftieshousewife.airgap.localstart.web;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The paths a framework registered a handler for, as patterns, from the agent's file of routes: a variable,
 * {@code {id}}, matches one part of a path, {@code *} any text in one part, {@code **} any parts, and a servlet's
 * mapping by extension, {@code *.jsp}, the extension in any folder. A catch-all,
 * {@code /**} or {@code /*}, which a framework registers to serve whatever files it holds, matches nothing, so a path
 * found only in a page or a script isn't taken for one the application serves. With no paths known, as for an
 * application whose framework the agent can't read, every path is served but a static file's: a script, a style
 * sheet, a source map, a picture or a font, none of which a request's behaviour is in.
 */
public final class RegisteredPaths {

    private static final Pattern TOKEN = Pattern.compile("\\{[^}]*}|\\*\\*|\\*");
    private static final Pattern STATIC_FILE = Pattern.compile(
            "\\.(?:m?js|css|map|png|jpe?g|gif|svg|ico|webp|woff2?|ttf|eot)$", Pattern.CASE_INSENSITIVE);
    private static final List<String> CATCH_ALLS = Arrays.asList("/**", "/*");
    private final List<Pattern> patterns;
    private final String root;
    private final Set<String> kept = new HashSet<>();

    private RegisteredPaths(final List<Pattern> patterns, final String root) {
        this.patterns = patterns;
        this.root = root.endsWith("/") ? root.substring(0, root.length() - 1) : root;
    }

    /**
     * @return no paths, so every path is served
     */
    public static RegisteredPaths none() {
        return new RegisteredPaths(new ArrayList<>(), "");
    }

    /**
     * @param file the agent's file of routes, or null
     * @param root the application's root address, which the file's paths are under
     * @return the paths it lists; none if there is no file or it lists none
     * @throws IOException if the file can't be read
     */
    public static RegisteredPaths in(final File file, final URL root) throws IOException {
        final List<Pattern> patterns = new ArrayList<>();
        if (file != null && file.isFile()) {
            for (final String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                pathIn(line).filter(RegisteredPaths::isMatchable)
                        .ifPresent(path -> patterns.add(Pattern.compile(regexOf(path))));
            }
        }
        return new RegisteredPaths(patterns, root.getPath());
    }

    /**
     * @param path a request's path, from the host
     * @return whether it is kept, or a registered path matches it under the root; with none known, whether it
     *     isn't a static file's
     */
    public boolean serves(final String path) {
        final boolean isKept = kept.contains(path);
        if (isKept || patterns.isEmpty()) {
            return isKept || !STATIC_FILE.matcher(path).find();
        }
        final String under = path.startsWith(root) ? path.substring(root.length()) : path;
        return patterns.stream().anyMatch(pattern -> pattern.matcher(under).matches());
    }

    /**
     * @param path the path, from the host, of a route always served, such as a start page or the login
     */
    public void keep(final String path) {
        kept.add(path);
    }

    // A line cut off as a start was stopped has no path
    private static Optional<String> pathIn(final String line) {
        try {
            return Optional.of(Values.text(Values.object(JsonText.parse(line), "a route"), "path", ""));
        } catch (IllegalArgumentException unreadable) {
            return Optional.empty();
        }
    }

    private static boolean isMatchable(final String path) {
        return (path.startsWith("/") || path.startsWith("*.")) && !CATCH_ALLS.contains(path);
    }

    // A servlet's mapping by extension, *.jsp, matches it in any folder
    private static String regexOf(final String path) {
        if (path.startsWith("*.")) {
            return ".*" + Pattern.quote(path.substring(1));
        }
        final StringBuilder regex = new StringBuilder();
        final Matcher token = TOKEN.matcher(path);
        int from = 0;
        while (token.find()) {
            regex.append(Pattern.quote(path.substring(from, token.start()))).append(wildcard(token.group()));
            from = token.end();
        }
        return regex.append(Pattern.quote(path.substring(from))).toString();
    }

    private static String wildcard(final String token) {
        if (token.startsWith("{")) {
            return "[^/]+";
        }
        return "**".equals(token) ? ".*" : "[^/]*";
    }
}
