package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A request's address and values as words for a Java name: each run of letters and digits, capitalised, a page's
// file type left out, and a path parameter, {clientId}, as ByClientId.
final class Words {

    private static final Pattern WORD = Pattern.compile("[A-Za-z0-9]++");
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

    // The path's first part, as words: /owners/1 as Owners, / as Home
    static String ofFirstPart(final String address) {
        final String first = of(withoutPageType(firstPartOf(address)));
        return first.isEmpty() ? "Home" : first;
    }

    private static String firstPartOf(final String address) {
        final String path = address.split("\\?", 2)[0];
        for (final String part : path.split("/")) {
            if (!part.isEmpty()) {
                return part;
            }
        }
        return "";
    }

    static String of(final String text) {
        final StringBuilder words = new StringBuilder();
        final Matcher word = WORD.matcher(text);
        while (word.find()) {
            words.append(word.group().substring(0, 1).toUpperCase(Locale.ROOT)).append(word.group().substring(1));
        }
        return words.toString();
    }

    private static String withoutPageType(final String part) {
        final String lower = part.toLowerCase(Locale.ROOT);
        return PAGE_TYPES.stream().filter(lower::endsWith).findFirst()
                .map(type -> part.substring(0, part.length() - type.length())).orElse(part);
    }
}
