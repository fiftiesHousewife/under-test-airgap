package io.github.fiftieshousewife.airgap.testbench.explore.login;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A login by a mailed code, done again from the login the loop recorded, for an application started again since, whose
 * earlier tokens it no longer takes: the request that asks for a code, the code the stand-in mailbox took of the
 * recorded code's length, and the request that sends it back. The token goes in each header the recorded login names.
 */
public final class LoginAgain {

    private static final int WAITS = 50;

    /** Sends a request of the login to the application, as every other request is sent. */
    public interface Sending {
        /**
         * @param sent the request
         * @return the response's text if it got a 2xx, else empty
         * @throws IOException if it couldn't be sent
         */
        Optional<String> send(Sent sent) throws IOException;
    }

    private LoginAgain() {
    }

    /**
     * @param folder the loop's folder, where the recorded login and the stand-in mailbox are
     * @param base the application's address, which the recorded requests' paths are under
     * @param sending how each request is sent
     * @return each header the token goes in, holding the token; none if the folder holds no login or it got none
     * @throws IOException if the login can't be read or sent
     */
    public static Map<String, String> headers(final File folder, final URL base, final Sending sending)
            throws IOException {
        final File file = new File(folder, RecordedLogin.FILE);
        if (!file.exists()) {
            return Collections.emptyMap();
        }
        final Map<?, ?> login = Values.object(JsonText.parse(new String(Files.readAllBytes(file.toPath()),
                StandardCharsets.UTF_8)), RecordedLogin.FILE);
        final Mailbox mailbox = new StandInMailbox(folder);
        final int before = mailbox.count();
        final int length = Values.number(login, "code_length", 0);
        final boolean asked = sending.send(request(Values.map(login, "asked"), base, "")).isPresent();
        final Optional<String> code = asked && length > 0 ? code(mailbox, before, length) : Optional.empty();
        final Map<String, String> headers = new LinkedHashMap<>();
        if (code.isPresent()) {
            sending.send(request(Values.map(login, "validated"), base, code.get()))
                    .flatMap(LoginTexts::tokenIn)
                    .ifPresent(t -> Values.texts(login, "headers").forEach(header -> headers.put(header, t)));
        }
        return headers;
    }

    // The newest code of the length given the mailbox took since the count given, waited for a little, as an
    // application may mail it after it responds
    private static Optional<String> code(final Mailbox mailbox, final int before, final int length) {
        for (int wait = 0; wait < WAITS; wait++) {
            final Optional<String> code = mailbox.count() <= before ? Optional.empty()
                    : mailbox.newestCodes().stream().filter(c -> c.length() == length).findFirst();
            if (code.isPresent() || !LoginSteps.pause()) {
                return code;
            }
        }
        return Optional.empty();
    }

    private static Sent request(final Map<?, ?> recorded, final URL base, final String code) throws IOException {
        final String type = Values.text(recorded, "content_type", "");
        return Sent.builder()
                .method(Values.text(recorded, "method", "POST"))
                .url(Urls.resolve(base, Values.text(recorded, "address", "").replace(RecordedLogin.CODE, code)))
                .headers(Collections.emptyMap())
                .contentType(type.isEmpty() ? null : type)
                .body(Values.text(recorded, "body", "").replace(RecordedLogin.CODE, code))
                .build();
    }
}
