package io.github.fiftieshousewife.airgap.testbench.explore.login;

import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.Builder;

/**
 * A login by a mailed code as the generated tests replay it (schema/airgap-explore-login.schema.json), in FILE in the
 * loop's folder: the request that asks for the code; the one that sends it back, with the code as {code}; the code's
 * length, so a test takes the mailed word of that length; the headers the token goes in; the response's field that
 * holds it; and each token the application gave, which a test's request sends as the token its own login got.
 */
@Builder(access = AccessLevel.PACKAGE)
public final class RecordedLogin {

    public static final String FILE = "explore-login.json";
    static final String CODE = "{code}";
    private final Sent asked;
    private final Sent validated;
    private final String code;
    private final Collection<String> headers;
    private final String token;
    private final Collection<String> given;

    static void write(final File folder, final Optional<RecordedLogin> login) throws IOException {
        final File file = new File(folder, FILE);
        if (login.isPresent()) {
            TextFiles.write(file, JsonWriting.of(login.get().toMap()) + "\n");
        } else {
            Files.deleteIfExists(file.toPath());
        }
    }

    /**
     * @param folder the loop's folder
     * @return each header the recorded login's token goes in, holding the last token the application gave, as a
     *     request sent to the application the loop kept running sends it; none if the folder holds no login
     * @throws IOException if the login can't be read
     */
    public static Map<String, String> headersIn(final File folder) throws IOException {
        final File file = new File(folder, FILE);
        final Map<String, String> headers = new LinkedHashMap<>();
        if (file.exists()) {
            final Map<?, ?> login = Values.object(JsonText.parse(new String(Files.readAllBytes(file.toPath()),
                    StandardCharsets.UTF_8)), FILE);
            final List<String> given = Values.texts(login, "tokens_given");
            if (!given.isEmpty()) {
                Values.texts(login, "headers").forEach(header -> headers.put(header, given.get(given.size() - 1)));
            }
        }
        return headers;
    }

    Map<String, Object> toMap() {
        final Map<String, Object> login = new LinkedHashMap<>();
        login.put("asked", request(asked, ""));
        login.put("validated", request(validated, code));
        login.put("code_length", code.length());
        login.put("headers", new ArrayList<>(headers));
        login.put("token", token);
        login.put("tokens_given", new ArrayList<>(given));
        return login;
    }

    private static Map<String, Object> request(final Sent sent, final String code) {
        final Map<String, Object> request = new LinkedHashMap<>();
        request.put("method", sent.getMethod());
        request.put("address", replaced(sent.getUrl().getFile(), code));
        request.put("content_type", sent.getContentType() == null ? "" : sent.getContentType());
        request.put("body", replaced(sent.getBody() == null ? "" : sent.getBody(), code));
        return request;
    }

    private static String replaced(final String text, final String code) {
        return code.isEmpty() ? text : text.replace(code, CODE);
    }
}
