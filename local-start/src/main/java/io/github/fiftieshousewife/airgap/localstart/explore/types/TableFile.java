package io.github.fiftieshousewife.airgap.localstart.explore.types;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.stream.Collectors;

/**
 * A table kept as JSON in the folder of the class that reads it: the rows of its one list.
 */
public final class TableFile {

    private TableFile() {
    }

    /**
     * @param reader the class whose folder holds the file
     * @param file the file's name, such as {@code java-types.json}
     * @param list the name of the list that holds the table's rows
     * @return the list's rows
     */
    public static List<Map<?, ?>> rows(final Class<?> reader, final String file, final String list) {
        try (InputStream in = reader.getResourceAsStream(file)) {
            if (in == null) {
                throw new IOException(String.format(Locale.ROOT, "the loop's own %s is missing from its jar", file));
            }
            final Map<?, ?> read = (Map<?, ?>) JsonText.parse(new Scanner(in, "UTF-8").useDelimiter("\\A").next());
            return Values.list(read, list).stream().map(row -> (Map<?, ?>) row).collect(Collectors.toList());
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        }
    }
}
