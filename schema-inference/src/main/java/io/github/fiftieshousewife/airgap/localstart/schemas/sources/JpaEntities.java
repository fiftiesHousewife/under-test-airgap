package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import io.github.fiftieshousewife.airgap.localstart.classfile.ClassFile;
import io.github.fiftieshousewife.airgap.localstart.classpath.ClassPathResources;
import io.github.fiftieshousewife.airgap.localstart.classpath.Resource;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// The tables an application's JPA entities map, read from its compiled classes without loading them: each
// @Entity's table, and its columns from the fields it and its @MappedSuperclasses declare (see EntityColumns). A
// class file that can't be read is passed over.
final class JpaEntities {

    private static final String[] PERSISTENCE = {"Ljakarta/persistence/", "Ljavax/persistence/"};

    private JpaEntities() {
    }

    // Takes places, the folders and archives the application's classes come from. Returns the tables the entities among
    // its own classes map: those in folders, or a war's or a Spring Boot jar's own classes, never a library's. Throws
    // IOException if a place can't be read.
    public static List<MappedTable> in(final List<File> places) throws IOException {
        final List<File> folders = places.stream().filter(File::isDirectory).collect(Collectors.toList());
        final List<File> archives = places.stream().filter(File::isFile).collect(Collectors.toList());
        final List<Resource> classes = new ArrayList<>(ClassPathResources.of(folders, name -> name.endsWith(".class")));
        classes.addAll(ClassPathResources.of(archives, name -> name.endsWith(".class")
                && (name.startsWith("BOOT-INF/classes/") || name.startsWith("WEB-INF/classes/"))));
        return of(classes);
    }

    static List<MappedTable> of(final List<Resource> resources) {
        final Map<String, ClassFile> mapped = new LinkedHashMap<>();
        resources.stream().filter(resource -> resource.getName().endsWith(".class") && mentionsPersistence(resource))
                .forEach(resource -> read(resource, mapped));
        final List<MappedTable> tables = new ArrayList<>();
        mapped.values().stream().filter(file -> annotated(file.getAnnotations(), "Entity"))
                .forEach(entity -> tables.add(new EntityColumns(entity, mapped).table()));
        return tables;
    }

    private static boolean mentionsPersistence(final Resource resource) {
        return resource.getText().contains(PERSISTENCE[0]) || resource.getText().contains(PERSISTENCE[1]);
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // a class file of any shape is read
    private static void read(final Resource resource, final Map<String, ClassFile> mapped) {
        try {
            final ClassFile file = ClassFile.of(resource.getText().getBytes(StandardCharsets.ISO_8859_1));
            mapped.put(file.getName(), file);
        } catch (IOException | RuntimeException unreadable) {
            // A class file this reader can't follow maps no table it can tell
        }
    }

    // The annotation's values, by JPA's simple name (Table, Column), under jakarta's package or javax's; null if absent
    static Map<String, Object> annotation(final Map<String, Map<String, Object>> annotations, final String simple) {
        final Map<String, Object> jakarta = annotations.get(PERSISTENCE[0] + simple + ";");
        return jakarta != null ? jakarta : annotations.get(PERSISTENCE[1] + simple + ";");
    }

    static boolean annotated(final Map<String, Map<String, Object>> annotations, final String simple) {
        return annotation(annotations, simple) != null;
    }
}
