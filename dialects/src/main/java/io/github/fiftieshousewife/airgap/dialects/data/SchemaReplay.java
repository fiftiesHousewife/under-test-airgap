package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Pattern;

/** A generated test's replay of the schema changes its request met, kept as SchemaChanges writes them. */
public final class SchemaReplay {

    private static final Pattern SEPARATOR = Pattern.compile(Pattern.quote(SchemaChanges.SEPARATOR));

    private SchemaReplay() {
    }

    /**
     * Replays the changes numbered, in order.
     *
     * @param database the database, opened beneath the dialect
     * @param numbers the changes' numbers, from 1
     * @param change the file of each change, by its number
     * @return whether any statement ran
     * @throws Exception what H2 throws, or if a file can't be read
     */
    public static boolean replayed(final Database database, final int[] numbers, final ChangeFile change)
            throws Exception {
        for (final int number : numbers) {
            final String text = new String(Files.readAllBytes(change.of(number).toPath()), StandardCharsets.UTF_8);
            for (final String statement : SEPARATOR.split(text)) {
                database.run(Sql.scripted(statement));
            }
        }
        return numbers.length > 0;
    }

    /** The file of a change, by its number. */
    public interface ChangeFile {

        /**
         * @param number the change's number, from 1
         * @return its file
         * @throws IOException if it can't be found or copied
         */
        File of(int number) throws IOException;
    }

}
