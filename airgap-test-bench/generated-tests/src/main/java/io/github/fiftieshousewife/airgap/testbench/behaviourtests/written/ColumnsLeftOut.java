package io.github.fiftieshousewife.airgap.testbench.behaviourtests.written;

import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntPredicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

// The columns a test's run fills afresh, which a generated test doesn't compare by value: each primary key, left out,
// and each foreign key, date, time and UUID column, as the stand-in logged them beside its data once the application
// started, compared as set, or left out where the explored run left it empty; and a column whose value is a UUID, a
// salted password hash or a random key, compared by its form (see ColumnForm). Each table is named <database>/<table>
final class ColumnsLeftOut {

    private static final int UUID_LENGTH = 36;
    private static final int SHORTEST_KEY = 16;
    private static final List<IntPredicate> KEY_CHARACTERS = Arrays.asList(Character::isUpperCase,
            Character::isLowerCase, Character::isDigit);
    private static final List<Integer> DASHES = Arrays.asList(8, 13, 18, 23);
    private static final Pattern HEXADECIMAL = Pattern.compile("[0-9a-f]+|[0-9A-F]+");
    private static final List<String> HASHES = Arrays.asList("2", "2a", "2b", "2x", "2y", "argon2id", "argon2i",
            "argon2d", "5", "6", "scrypt");

    private final Map<String, Set<String>> made = new HashMap<>();
    private final Map<String, List<String>> keys = new HashMap<>();

    private ColumnsLeftOut() {
    }

    // kept: the loop's folder, with calls-made-columns.jsonl and calls-foreign-keys.jsonl in it
    static ColumnsLeftOut in(final File kept) {
        final ColumnsLeftOut left = new ColumnsLeftOut();
        Arrays.stream(Optional.ofNullable(kept.listFiles((ignoredFolder, name) -> name.endsWith("-made-columns.jsonl")
                || name.endsWith("-foreign-keys.jsonl"))).orElse(new File[0]))
                .flatMap(ColumnsLeftOut::linesOf).filter(line -> !line.trim().isEmpty())
                .forEach(line -> left.add((Map<?, ?>) JsonText.parse(line)));
        return left;
    }

    private static Stream<String> linesOf(final File log) {
        try {
            return Arrays.stream(TextFiles.read(log).split("\n"));
        } catch (final IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }

    private void add(final Map<?, ?> line) {
        final String table = String.format(Locale.ROOT, "%s/%s", Values.text(line, "database", ""),
                Values.text(line, "table", ""));
        final String column = Values.text(line, "column", "");
        made.computeIfAbsent(table, ignoredNamed -> new HashSet<>()).add(column);
        if ("primary-key".equals(Values.text(line, "made", ""))) {
            keys.computeIfAbsent(table, ignoredNamed -> new ArrayList<>()).add(column);
        }
    }

    List<String> primaryKey(final String table) {
        return keys.getOrDefault(table, new ArrayList<>());
    }

    // A primary key, or a column filled afresh that the explored run left empty, which a test's run may fill
    boolean leavesOut(final String table, final String column, final String value) {
        return primaryKey(table).contains(column)
                || value == null && made.getOrDefault(table, new HashSet<>()).contains(column);
    }

    // The form a column is compared by; none for one compared by its value
    Optional<ColumnForm> formOf(final String table, final String column, final String value) {
        if (value == null) {
            return Optional.empty();
        }
        return made.getOrDefault(table, new HashSet<>()).contains(column) ? Optional.of(ColumnForm.made())
                : formOf(value);
    }

    private static Optional<ColumnForm> formOf(final String value) {
        if (isUuid(value)) {
            return Optional.of(ColumnForm.uuid());
        }
        return isRandomKey(value) ? Optional.of(ColumnForm.randomKey(value.length()))
                : hashAlgorithm(value).map(ColumnForm::startingWith);
    }

    private static boolean isUuid(final String value) {
        if (value.length() != UUID_LENGTH || !DASHES.stream().allMatch(at -> value.charAt(at) == '-')) {
            return false;
        }
        try {
            UUID.fromString(value);
            return true;
        } catch (final IllegalArgumentException notOne) {
            return false;
        }
    }

    // A key an application draws at random, such as a password reset's or a login's token: 16 letters and digits or
    // more, with upper case, lower case and digits all in it, or hexadecimal digits of one case, letters and digits
    // both, as a UUID written without its dashes is; a name, a code or a word written by a person seldom is either
    private static boolean isRandomKey(final String value) {
        return value.length() >= SHORTEST_KEY && value.chars().allMatch(ColumnsLeftOut::isLetterOrDigit)
                && (KEY_CHARACTERS.stream().allMatch(kind -> value.chars().anyMatch(kind)) || isHexadecimal(value));
    }

    private static boolean isHexadecimal(final String value) {
        return HEXADECIMAL.matcher(value).matches() && value.chars().anyMatch(Character::isDigit)
                && value.chars().anyMatch(Character::isLetter);
    }

    private static boolean isLetterOrDigit(final int character) {
        return character < 128 && Character.isLetterOrDigit(character);
    }

    // $2a$10$..., as bcrypt writes it, with {bcrypt} before it as Spring Security's DelegatingPasswordEncoder writes:
    // the text up to the algorithm's name and the $ after it, {bcrypt}$2a$
    private static Optional<String> hashAlgorithm(final String value) {
        final int start = value.startsWith("{") ? value.indexOf('}') + 1 : 0;
        final String[] parts = value.substring(start).split("\\$", 3);
        return parts.length == 3 && parts[0].isEmpty() && isHashAlgorithm(parts[1])
                ? Optional.of(String.format(Locale.ROOT, "%s$%s$", value.substring(0, start), parts[1]))
                : Optional.empty();
    }

    private static boolean isHashAlgorithm(final String name) {
        return HASHES.contains(name) || name.startsWith("pbkdf2");
    }
}
