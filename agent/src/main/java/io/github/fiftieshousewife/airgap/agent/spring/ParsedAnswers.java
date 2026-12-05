package io.github.fiftieshousewife.airgap.agent.spring;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Json;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.shared.text.Secrets;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/**
 * The type an application parses each response into, for local start's stand-in servers: for each request a Spring or
 * Feign client sends, its method, URL, the type (as {@code List<com.example.Rate>}) and the JSON library, one JSON
 * line each in {@code <report>-parsed.jsonl}. Read by reflection from the clients' own objects, since the agent is
 * built without them. Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class ParsedAnswers {

    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static final String LOCAL_START = "local-start";
    private static final String REPORT_ENDING = ".jsonl";
    private static final Set<String> NOTED = new HashSet<>();
    private static volatile File file;

    private ParsedAnswers() {
    }

    /**
     * Starts noting, for a start by the local-start loop.
     *
     * @param run the kind of JVM: notes are kept only for {@code local-start}
     */
    public static void open(final Path report, final String run) {
        final Path name = report.getFileName();
        file = LOCAL_START.equals(run) && name != null
                ? report.resolveSibling(withoutEnding(name.toString()) + "-parsed.jsonl").toFile()
                : null;
        synchronized (NOTED) {
            NOTED.clear();
        }
    }

    /**
     * {@code RestTemplate} is sending a request.
     *
     * @param arguments its {@code doExecute}'s arguments: among them the URL, the method and the answer's extractor
     */
    public static void restTemplate(final Object... arguments) {
        if (arguments != null && noting()) {
            try {
                note(RestTemplates.request(URI.class.getName(), arguments));
            } finally {
                OWN_WORK.ends();
            }
        }
    }

    /**
     * {@code RestClient} is about to read an answer.
     *
     * @param spec its response spec
     * @param type the class or type reference the answer is read into
     */
    public static void restClient(final Object spec, final Object type) {
        if (noting()) {
            try {
                note(ClientRequests.restClient(spec, type));
            } finally {
                OWN_WORK.ends();
            }
        }
    }

    /**
     * {@code WebClient} is about to read an answer.
     *
     * @param spec its response spec
     * @param type the class or type reference the answer is read into
     * @param method the spec's method: a Flux or a list reads a JSON list
     */
    public static void webClient(final Object spec, final Object type, final String method) {
        if (noting()) {
            try {
                note(ClientRequests.webClient(spec, type, method));
            } finally {
                OWN_WORK.ends();
            }
        }
    }

    /**
     * A Feign decoder is about to read an answer.
     *
     * @param decoder the decoder, whose class says which JSON library reads it
     * @param response the response, which holds its request
     * @param type the type the answer is read into
     */
    public static void feign(final Object decoder, final Object response, final Object type) {
        if (noting()) {
            try {
                note(ClientRequests.feign(decoder, response, type));
            } finally {
                OWN_WORK.ends();
            }
        }
    }

    // In a local start, and not inside the agent's own work: starts the agent's own work, which the caller ends
    private static boolean noting() {
        if (file == null || Gate.isDeciding()) {
            return false;
        }
        OWN_WORK.starts();
        return true;
    }

    private static void note(final String[] request) {
        final File into = file;
        if (request.length == 0 || into == null) {
            return;
        }
        final Json line = new Json().field("method", request[0]).field("url", Secrets.removedFrom(request[1]))
                .field("type", request[2]);
        try {
            write(into, (request[3].isEmpty() ? line : line.field("parser", request[3])).toString());
        } catch (IOException | RuntimeException unwritable) {
            // A request the agent can't note is left out: its answer stays the stand-in server's default.
        }
    }

    private static void write(final File into, final String line) throws IOException {
        synchronized (NOTED) {
            if (NOTED.add(line)) {
                try (OutputStream out = new FileOutputStream(into, true)) {
                    out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                }
            }
        }
    }

    private static String withoutEnding(final String name) {
        return name.endsWith(REPORT_ENDING) ? name.substring(0, name.length() - REPORT_ENDING.length()) : name;
    }
}
