package io.github.fiftieshousewife.airgap.testbench.fortesting.buildfiles;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

// The coordinates to add to a pom, each library Spring Boot manages written without its version where the pom takes
// Spring Boot's dependency management, by its parent or by importing its BOM: in Maven a version written on a
// dependency wins over the managed one, so the build's own Liquibase is kept, not replaced by the one the test bench
// was built with. Gradle settles two versions by taking the newer, so a Gradle build needs none of this.
final class SpringBootManaged {

    private static final List<String> MANAGED = Collections.singletonList("org.liquibase:liquibase-core");
    private static final List<String> BOOT = Arrays.asList("<artifactId>spring-boot-starter-parent<",
            "<artifactId>spring-boot-dependencies<");

    private SpringBootManaged() {
    }

    static List<String> of(final String pom, final List<String> coordinates) {
        if (BOOT.stream().noneMatch(pom::contains)) {
            return coordinates;
        }
        return coordinates.stream().map(SpringBootManaged::withoutVersionIfManaged).collect(Collectors.toList());
    }

    private static String withoutVersionIfManaged(final String coordinates) {
        final String library = coordinates.substring(0, coordinates.lastIndexOf(':'));
        return MANAGED.contains(library) ? library : coordinates;
    }
}
