package io.github.fiftieshousewife.airgap.testbench.fortesting.buildfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// In a pom that takes Spring Boot's dependency management, Liquibase is added with no version, so the one Spring Boot
// pins is used; everything else, and every library in a pom without it, keeps the test bench's version.
class SpringBootManagedTest {

    private static final List<String> NEEDED = Arrays.asList("org.liquibase:liquibase-core:4.33.0",
            "com.h2database:h2:2.5.252");
    private static final String PARENT = "<project>\n  <parent>\n    <groupId>org.springframework.boot</groupId>\n"
            + "    <artifactId>spring-boot-starter-parent</artifactId>\n  </parent>\n</project>\n";

    @Test
    void leavesLiquibasesVersionToSpringBootWhereThePomTakesItsManagement() {
        assertAll(
                () -> assertThat(SpringBootManaged.of(PARENT, NEEDED))
                        .containsExactly("org.liquibase:liquibase-core", "com.h2database:h2:2.5.252"),
                () -> assertThat(SpringBootManaged.of(PARENT.replace("spring-boot-starter-parent",
                        "spring-boot-dependencies"), NEEDED)).startsWith("org.liquibase:liquibase-core"),
                () -> assertThat(SpringBootManaged.of("<project/>", NEEDED)).isEqualTo(NEEDED),
                () -> assertThat(PomLines.added(PARENT.replace("</project>", "  <dependencies>\n  </dependencies>\n"
                        + "</project>"), NEEDED)).contains("<artifactId>liquibase-core</artifactId>\n"
                        + "      <scope>test</scope>").contains("<version>2.5.252</version>"));
    }
}
