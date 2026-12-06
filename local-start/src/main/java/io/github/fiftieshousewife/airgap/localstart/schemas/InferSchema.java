package io.github.fiftieshousewife.airgap.localstart.schemas;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.classpath.ClassPathResources;
import io.github.fiftieshousewife.airgap.localstart.schemas.reading.Recorded;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.HbmMappings;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.MappedTable;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Infers a database's schema from the SQL the agent recorded an application sending, and writes it as DDL for a
 * person to review (see {@link Inference} and {@link SchemaDdl}).
 */
public final class InferSchema {

    private InferSchema() {
    }

    /**
     * @param arguments the database's dialect, the file to write the DDL to, and the record's files ({@code .jsonl}),
     *     oldest first; any other file or folder named is a place to read Hibernate's mapping files from: a jar, a war
     *     or a folder of classes
     * @throws IOException if a file can't be read or written
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Files named by the person or the loop")
    public static void main(final String... arguments) throws IOException {
        if (arguments.length < 3) {
            throw new IllegalArgumentException("Give the dialect, the file to write and the record's files");
        }
        final List<Path> records = new ArrayList<>();
        final List<File> places = new ArrayList<>();
        for (final String name : Arrays.asList(arguments).subList(2, arguments.length)) {
            if (name.endsWith(".jsonl")) {
                records.add(Paths.get(name));
            } else {
                places.add(new File(name));
            }
        }
        final List<MappedTable> mapped = HbmMappings.of(ClassPathResources.of(places, HbmMappings::wants));
        final String ddl = SchemaDdl.of(Inference.of(Recorded.read(records, null), mapped), arguments[0]);
        Files.write(Paths.get(arguments[1]), ddl.getBytes(StandardCharsets.UTF_8));
    }
}
