package io.github.fiftieshousewife.airgap.localstart.answers;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

// A type as Java writes a generic type's name, java.util.List<com.example.Rate> or com.example.Rate[]: its class,
// its type arguments, and how many array dimensions. A wrapper an HTTP client reads an answer through
// (ResponseEntity, Optional, Mono, CompletableFuture) is taken off, and a Flux becomes a list of what it streams,
// since the answer is the thing inside.
final class TypeNames {

    private static final Pattern WILDCARD = Pattern.compile("^\\? (extends|super) ");
    private static final List<String> WRAPPERS = Arrays.asList("org.springframework.http.ResponseEntity",
            "org.springframework.http.HttpEntity", "java.util.Optional", "reactor.core.publisher.Mono",
            "java.util.concurrent.CompletableFuture", "java.util.concurrent.CompletionStage",
            "java.util.concurrent.Future");
    private static final String FLUX = "reactor.core.publisher.Flux";

    final String name;
    final List<TypeNames> arguments;
    final int arrays;

    private TypeNames(final String name, final List<TypeNames> arguments, final int arrays) {
        this.name = name;
        this.arguments = Collections.unmodifiableList(arguments);
        this.arrays = arrays;
    }

    static TypeNames parse(final String text) {
        final String type = WILDCARD.matcher(text.trim()).replaceFirst("");
        int arrays = 0;
        String rest = type;
        while (rest.endsWith("[]")) {
            arrays++;
            rest = rest.substring(0, rest.length() - 2).trim();
        }
        final int open = rest.indexOf('<');
        if (open < 0 || !rest.endsWith(">")) {
            return new TypeNames("?".equals(rest) ? "java.lang.Object" : rest, Collections.<TypeNames>emptyList(),
                    arrays);
        }
        return new TypeNames(rest.substring(0, open), argumentsOf(rest.substring(open + 1, rest.length() - 1)), arrays);
    }

    // The type arguments, split at the commas between them, not those inside their own arguments
    private static List<TypeNames> argumentsOf(final String text) {
        final List<TypeNames> arguments = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int at = 0; at < text.length(); at++) {
            final char c = text.charAt(at);
            depth += nesting(c);
            if (c == ',' && depth == 0) {
                arguments.add(parse(text.substring(start, at)));
                start = at + 1;
            }
        }
        arguments.add(parse(text.substring(start)));
        return arguments;
    }

    private static int nesting(final char c) {
        if (c == '<') {
            return 1;
        }
        return c == '>' ? -1 : 0;
    }

    // The type the answer itself has: wrappers taken off, a Flux a list
    TypeNames answer() {
        if (arrays != 0 || arguments.size() != 1) {
            return this;
        }
        final TypeNames inside = arguments.get(0).answer();
        if (WRAPPERS.contains(name)) {
            return inside;
        }
        return FLUX.equals(name) ? new TypeNames("java.util.List", Collections.singletonList(inside), 0) : this;
    }

    @Override
    public String toString() {
        final StringBuilder text = new StringBuilder(name);
        if (!arguments.isEmpty()) {
            final List<String> each = new ArrayList<>();
            arguments.forEach(argument -> each.add(argument.toString()));
            text.append('<').append(String.join(", ", each)).append('>');
        }
        for (int i = 0; i < arrays; i++) {
            text.append("[]");
        }
        return text.toString();
    }
}
