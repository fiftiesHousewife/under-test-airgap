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

// A table kept as JSON beside this class: the rows of its one list
final class TableFile {

    private TableFile() {
    }

    static List<Map<?, ?>> rows(final String file, final String list) {
        try (InputStream in = TableFile.class.getResourceAsStream(file)) {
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
