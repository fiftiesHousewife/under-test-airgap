package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// A Java regular expression written in brics automaton's syntax, where the two differ: \d, \w and \s as the classes
// they stand for, a group that captures nothing as a group, and a quote escaped, as brics reads one as the start of a
// string. Anything else written with a backslash and a letter or digit (\b, \p{..}, \1), and any other group starting
// (?, has no form there, so there is none: brics would read \d as the letter d
final class BricsSyntax {

    private static final Map<Character, String> CLASSES = new HashMap<>();
    private static final String QUOTE = "\\\"";

    static {
        CLASSES.put('d', "0-9");
        CLASSES.put('w', "a-zA-Z0-9_");
        CLASSES.put('s', " \t\n\r\f");
    }

    private final String regex;
    private final StringBuilder out = new StringBuilder();
    private int at;
    private boolean inClass;

    private BricsSyntax(final String regex) {
        this.regex = regex;
    }

    static Optional<String> of(final String regex) {
        final BricsSyntax syntax = new BricsSyntax(regex);
        while (syntax.at < regex.length()) {
            if (!syntax.step()) {
                return Optional.empty();
            }
        }
        return Optional.of(syntax.out.toString());
    }

    private boolean step() {
        final char c = regex.charAt(at++);
        if (c == '\\') {
            return escaped();
        }
        if (c == '(' && isFlagged()) {
            return group();
        }
        plain(c);
        return true;
    }

    private void plain(final char c) {
        inClass = c == '[' || inClass && c != ']';
        out.append(c == '"' ? QUOTE : String.valueOf(c));
    }

    // A group that starts (?, outside a class
    private boolean isFlagged() {
        return !inClass && regex.startsWith("?", at);
    }

    private boolean group() {
        if (!regex.startsWith("?:", at)) {
            return false;
        }
        at += 2;
        out.append('(');
        return true;
    }

    private boolean escaped() {
        if (at >= regex.length()) {
            return false;
        }
        final char e = regex.charAt(at++);
        final String members = CLASSES.get(e);
        if (members != null) {
            out.append(inClass ? members : "[" + members + "]");
            return true;
        }
        out.append('\\').append(e);
        return !Character.isLetterOrDigit(e);
    }
}
