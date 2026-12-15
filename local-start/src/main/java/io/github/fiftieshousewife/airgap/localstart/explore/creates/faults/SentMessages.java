package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.servers.Exchanges;
import io.github.fiftieshousewife.airgap.localstart.servers.mail.MailServers;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The messages the application sent out during the run, newest first: each mail the mail stand-in took, whole; and
// the text of each request an HTTP stand-in took, as an SMS gateway is sent a message. A request's text is its body's
// and query's values that hold a space, the sentences of a message, so a phone number or an id isn't read as a code
public final class SentMessages {

    private SentMessages() {
    }

    /**
     * @param folder the loop's folder, where the stand-ins' logs are
     * @param values the values a request sent
     * @return whether one is a code one of the messages the application sent out holds (see MailedWords), as a code a
     *     login step sends back is
     */
    public static boolean holdsCode(final File folder, final Collection<String> values) {
        return newestFirst(folder).stream().anyMatch(sent -> MailedWords.codesIn(sent).stream()
                .anyMatch(values::contains));
    }

    /**
     * @param folder the loop's folder, where the stand-ins' logs are
     * @return the codes the newest message the application sent out holds (see MailedWords), none if it sent none
     */
    public static List<String> newestCodes(final File folder) {
        return newestFirst(folder).stream().findFirst().map(MailedWords::codesIn).orElse(Collections.emptyList());
    }

    /**
     * @param folder the loop's folder, where the stand-ins' logs are
     * @return how many messages the application has sent out
     */
    public static int count(final File folder) {
        return newestFirst(folder).size();
    }

    // Read from the loop's folder at each call, of two at one time the later line first; none from a log unread
    static List<String> newestFirst(final File folder) {
        final List<Map.Entry<Instant, String>> sent = new ArrayList<>();
        lines(new File(folder, MailServers.LOG)).forEach(line -> sent.add(timed(line, String.valueOf(
                line.get("message")))));
        lines(new File(folder, Exchanges.FILE)).forEach(line -> sentences(line).ifPresent(text -> sent.add(
                timed(line, text))));
        Collections.reverse(sent);
        return sent.stream().sorted(Comparator.comparing(Map.Entry<Instant, String>::getKey).reversed())
                .map(Map.Entry::getValue).collect(Collectors.toList());
    }

    private static Map.Entry<Instant, String> timed(final Map<?, ?> line, final String text) {
        try {
            return new AbstractMap.SimpleImmutableEntry<>(Instant.parse(String.valueOf(line.get("time"))), text);
        } catch (DateTimeParseException untimed) {
            return new AbstractMap.SimpleImmutableEntry<>(Instant.EPOCH, text);
        }
    }

    private static Optional<String> sentences(final Map<?, ?> line) {
        final String text = Stream.of(line.get("request_body"), line.get("query")).filter(Objects::nonNull)
                .map(String::valueOf).flatMap(SentMessages::values).filter(value -> value.contains(" "))
                .collect(Collectors.joining("\n"));
        return text.isEmpty() ? Optional.empty() : Optional.of(text);
    }

    // A JSON body's text values at any depth, else a form's or query's values decoded
    private static Stream<String> values(final String sent) {
        try {
            return texts(JsonText.parse(sent));
        } catch (IllegalArgumentException notJson) {
            return Arrays.stream(sent.split("&")).map(pair -> decoded(pair.substring(pair.indexOf('=') + 1)));
        }
    }

    private static Stream<String> texts(final Object value) {
        if (value instanceof Map) {
            return ((Map<?, ?>) value).values().stream().flatMap(SentMessages::texts);
        }
        if (value instanceof List) {
            return ((List<?>) value).stream().flatMap(SentMessages::texts);
        }
        return value instanceof String ? Stream.of((String) value) : Stream.empty();
    }

    private static String decoded(final String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException | IllegalArgumentException unreadable) {
            return value;
        }
    }

    private static List<Map<?, ?>> lines(final File log) {
        try {
            return Arrays.stream(TextFiles.readOr(log, "").split("\n")).filter(line -> !line.trim().isEmpty())
                    .map(JsonText::parse).filter(Map.class::isInstance).map(line -> (Map<?, ?>) line)
                    .collect(Collectors.toList());
        } catch (IOException | IllegalArgumentException unread) {
            return Collections.emptyList();
        }
    }
}
