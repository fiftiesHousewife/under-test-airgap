package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The fields to send every time after an operation was responded to with 400: each field an error in the response
 * names (see {@link ErrorEntries}'s formats) that wasn't sent, since many APIs name a mandatory field that is
 * missing, even one no document gives; a path to it, as bean validation names one, by its last part. One that was
 * sent isn't added to every request, nor one an error says the application doesn't take, which an application may
 * list whether it was sent or not.
 */
public final class Rejections {

    private static final Pattern NOT_TAKEN = Pattern.compile("(?<!value )(?:is )?not supported(?! value)"
            + "|(?<!value[ ._])unsupported(?! value)|unrecogni[sz]ed|not allowed"
            + "|cannot (also )?be provided|must not be (provided|present|sent)"
            + "|(?:supported|allowed|permitted) only (?:for|when|with)"
            + "|only (?:supported|allowed|permitted) (?:for|when|with)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NOT_VALID = Pattern.compile("invalid|not a valid|unsupported value|cannot be parsed"
            + "|well-formed|must match|must be an? (?:\\w+ )?(?:number|integer|decimal|boolean|date)"
            + "|already[ _-](?:used|exists?|taken|in[ _-]use|registered)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern TOO_LONG = Pattern.compile("max(?:imum)? length(?: is| of)? (\\d{1,6})"
            + "|(?:size|length) must be between \\d{1,6} and (\\d{1,6})"
            + "|(?:must not exceed|at most|no more than|up to|maximum (?:size )?(?:of|is)) (\\d{1,6}) char"
            + "|must be (\\d{1,6}) char\\w* or (?:fewer|less)", Pattern.CASE_INSENSITIVE);

    private Rejections() {
    }

    /**
     * @param operation the operation responded to with 400
     * @param response the response's body
     * @param sent the fields the request held, with their values
     * @return the fields to send every time from now: none in its path, which are always sent, nor a value sent
     */
    public static Set<String> toSend(final Operation operation, final String response, final Map<String, String> sent) {
        final Set<String> names = ErrorEntries.of(response).stream().filter(entry -> !entry.getName().isEmpty()
                        && !entry.says(NOT_TAKEN))
                .map(entry -> entry.among(operation.fields().keySet()).orElse(entry.lastPart()))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        names.removeIf(name -> operation.isInPath(name) || sent.containsKey(name) || sent.containsValue(name));
        return names;
    }

    /**
     * The fields a 400 names as ones the application doesn't take, or not with the others sent, such as
     * {@code "The parameter fullName cannot also be provided when firstName is populated"} or Jackson's
     * {@code "Unrecognized field \"legacyFee\""}: an API document lists every field an operation takes, but not which
     * can't go together, nor those a version of the application dropped.
     *
     * @param response the response's body
     * @param sent the fields the request held, with their values
     * @return those of them to send only in their own turn from now
     */
    public static Set<String> toSendAlone(final String response, final Map<String, String> sent) {
        return namedWhere(NOT_TAKEN, response, sent);
    }

    /**
     * The fields a 400 names as holding a value the application can't read, such as {@code "The parameter
     * quantity has value: true which is invalid integer value"} or {@code "must be a well-formed email address"}, and
     * those an error names that echoes the value sent among its details, whatever its words: an API document's
     * example may be wrong.
     *
     * @param response the response's body
     * @param sent the fields the request held, with their values
     * @return those of them whose value sent isn't to be sent again
     */
    public static Set<String> withValuesNotValid(final String response, final Map<String, String> sent) {
        final Set<String> names = namedWhere(NOT_VALID, response, sent);
        ErrorEntries.of(response).forEach(entry -> entry.among(sent.keySet())
                .filter(name -> entry.holds(sent.get(name))).ifPresent(names::add));
        return names;
    }

    // The sent fields an error saying what the pattern matches names: by its name, by a value sent, as an application
    // that names the value it couldn't read does, or, for an error naming none, quoted in its text or just before
    // "already", as in login-already-used
    private static Set<String> namedWhere(final Pattern saying, final String response, final Map<String, String> sent) {
        final Set<String> names = new LinkedHashSet<>();
        ErrorEntries.of(response).stream().filter(entry -> entry.says(saying)).forEach(entry -> {
            final Optional<String> named = entry.among(sent.keySet());
            final Optional<String> byValue = sent.entrySet().stream().filter(each -> !entry.getName().isEmpty()
                    && each.getValue().equals(entry.getName())).map(Map.Entry::getKey).findFirst();
            if (named.isPresent() || byValue.isPresent()) {
                names.add(named.orElseGet(byValue::get));
            } else if (entry.getName().isEmpty()) {
                entry.firstQuoted(sent.keySet()).map(Optional::of)
                        .orElseGet(() -> entry.namedBefore(sent.keySet(), "already")).ifPresent(names::add);
            }
        });
        return names;
    }

    /**
     * The most characters a 400 says each field sent takes, as {@code "exceeds max length of 4"}, Bean Validation's
     * {@code "size must be between 0 and 4"} or {@code "is too long (maximum is 4 characters)"}.
     *
     * @param response the response's body
     * @param sent the fields the request held, with their values
     * @return the most characters each field named takes, by its name
     */
    public static Map<String, Integer> mostCharacters(final String response, final Map<String, String> sent) {
        final Map<String, Integer> most = new LinkedHashMap<>();
        ErrorEntries.of(response).forEach(entry -> {
            final Matcher limit = TOO_LONG.matcher(entry.getTexts());
            if (limit.find()) {
                entry.among(sent.keySet()).ifPresent(name -> most.merge(name, firstNumber(limit), Math::min));
            }
        });
        return most;
    }

    private static int firstNumber(final Matcher limit) {
        for (int group = 1;; group++) {
            if (limit.group(group) != null) {
                return Integer.parseInt(limit.group(group));
            }
        }
    }

    /**
     * @param response a response's body
     * @param fields fields a request left out
     * @return whether an error in it names one of them
     */
    public static boolean namesAny(final String response, final Collection<String> fields) {
        return ErrorEntries.of(response).stream().anyMatch(entry -> entry.among(fields).isPresent());
    }

    /**
     * @param response a response's body
     * @return the first field an error in it names, or empty: the field a 400 was about, for a test's name
     */
    public static String firstNamed(final String response) {
        return ErrorEntries.of(response).stream().map(ErrorEntry::getName).filter(name -> !name.isEmpty()).findFirst()
                .orElse("");
    }
}
