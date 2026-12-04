package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The tables an application's ORM maps: Hibernate's mapping files' first, then its JPA entities'. */
public final class MappedTables {

    private MappedTables() {
    }

    /**
     * @param files the files read from its class path, mapping files among them
     * @param places the folders and archives its classes come from
     * @return every table mapped
     * @throws IOException if a place can't be read
     */
    public static List<MappedTable> of(final List<Resource> files, final List<File> places) throws IOException {
        final List<MappedTable> mapped = new ArrayList<>(HbmMappings.of(files));
        mapped.addAll(JpaEntities.in(places));
        return mapped;
    }
}
