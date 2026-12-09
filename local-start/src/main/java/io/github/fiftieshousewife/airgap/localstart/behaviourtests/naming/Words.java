package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.lang.model.SourceVersion;
import java.util.stream.Collectors;

// A request's address and values as words for a Java name: each run of letters and digits, capitalised, a page's
// file type left out, and a path parameter, {clientId}, as ByClientId.
final class Words {

    private static final Pattern BEFORE_CAPITAL = Pattern.compile("(?=[A-Z])");
    private static final Pattern CAMEL_CASE_BREAK = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");
    private static final Pattern WORD = Pattern.compile("[A-Za-z0-9]++");
    private static final Pattern NUMBER = Pattern.compile("\\d++(?:\\.\\d++)*+");
    private static final Pattern QUERY = Pattern.compile("\\?");
    private static final Pattern NOT_WORD = Pattern.compile("[^A-Za-z0-9]++");
    private static final int LEADING_PARTS = 2;
    private static final List<String> PAGE_TYPES = Arrays.asList(".html", ".htm", ".jsp", ".jspx", ".xhtml", ".do",
            ".action", ".php");

    private Words() {
    }

    // /owners/{ownerId}/pets.html as OwnersByOwnerIdPets
    static String ofPath(final String address) {
        final StringBuilder words = new StringBuilder();
        for (final String part : address.split("/")) {
            words.append(part.startsWith("{") ? "By" : "").append(of(withoutPageType(part)));
        }
        return words.toString();
    }

    // /owners/1/edit as OwnersEdit, and / as TheRoot: the numbers in a path, ids and versions such as 5.3.2, differ
    // from one request or one release to the next
    static String ofPathWithoutNumbers(final String address) {
        final String words = ofPath(Arrays.stream(QUERY.split(address, 2)[0].split("/"))
                .filter(part -> !NUMBER.matcher(part).matches()).collect(Collectors.joining("/")));
        return words.isEmpty() ? "TheRoot" : words;
    }

    // The path's first two parts that are words, numbers and parameters left out: /owners/1/edit as OwnersEdit,
    // / as Home
    static String ofLeadingParts(final String address) {
        final String leading = Arrays.stream(QUERY.split(address, 2)[0].split("/"))
                .filter(part -> !part.isEmpty() && !part.startsWith("{") && !NUMBER.matcher(part).matches())
                .limit(LEADING_PARTS).map(part -> of(withoutPageType(part))).collect(Collectors.joining());
        return leading.isEmpty() ? "Home" : leading;
    }

    // The path's first part that is a word, as a package's name: /owners/1/edit as owners; one that Java keeps for
    // itself, or that starts with a digit, after "the"
    static String ofPackage(final String address) {
        final String first = BEFORE_CAPITAL.split(ofLeadingParts(address), 2)[0].toLowerCase(Locale.ROOT);
        return SourceVersion.isKeyword(first) || Character.isDigit(first.charAt(0)) ? "the" + first : first;
    }

    // A name as lower-case words: glClosureId as "gl closure id", createGLClosure as "create gl closure"
    static String spoken(final String name) {
        return NOT_WORD.matcher(String.join(" ", CAMEL_CASE_BREAK.split(name.trim()))).replaceAll(" ").trim()
                .toLowerCase(Locale.ROOT);
    }

    static String of(final String text) {
        final StringBuilder words = new StringBuilder();
        final Matcher word = WORD.matcher(text);
        while (word.find()) {
            words.append(word.group().substring(0, 1).toUpperCase(Locale.ROOT)).append(word.group().substring(1));
        }
        return words.toString();
    }

    static String withoutPageType(final String part) {
        final String lower = part.toLowerCase(Locale.ROOT);
        return PAGE_TYPES.stream().filter(lower::endsWith).findFirst()
                .map(type -> part.substring(0, part.length() - type.length())).orElse(part);
    }
}
