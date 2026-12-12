package io.github.fiftieshousewife.airgap.localstart.behaviourtests.written;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import java.util.Locale;

/**
 * How a generated test compares a column whose value its run made afresh: by a Hamcrest matcher of the value's form,
 * {@code notNullValue()} for a column the stand-in logged as made, such as a date or a foreign key,
 * {@code matchesPattern} for a UUID or a random key and {@code startsWith} for a salted password hash's algorithm.
 * MATCHERS is Hamcrest's class of them.
 */
public final class ColumnForm {

    public static final ClassName MATCHERS = ClassName.get("org.hamcrest", "Matchers");
    private static final String UUID_PATTERN = String.format(Locale.ROOT, "%1$s{8}-%1$s{4}-%1$s{4}-%1$s{4}-%1$s{12}",
            "[0-9a-fA-F]");

    private final String matcher;
    private final String argument;

    private ColumnForm(final String matcher, final String argument) {
        this.matcher = matcher;
        this.argument = argument;
    }

    static ColumnForm made() {
        return new ColumnForm("notNullValue", null);
    }

    static ColumnForm uuid() {
        return new ColumnForm("matchesPattern", UUID_PATTERN);
    }

    static ColumnForm randomKey(final int length) {
        return new ColumnForm("matchesPattern", String.format(Locale.ROOT, "[0-9A-Za-z]{%d}", length));
    }

    static ColumnForm startingWith(final String prefix) {
        return new ColumnForm("startsWith", prefix);
    }

    // Whether it holds only that the column is set, which alone doesn't make an update worth a test's check
    boolean onlySet() {
        return argument == null;
    }

    // The matcher's name is in the format, not an argument, so JavaPoet imports it statically
    CodeBlock code() {
        return argument == null ? CodeBlock.of(String.format(Locale.ROOT, "$T.%s()", matcher), MATCHERS)
                : CodeBlock.of(String.format(Locale.ROOT, "$T.%s($S)", matcher), MATCHERS, argument);
    }
}
