package io.github.fiftieshousewife.airgap.localstart.fortesting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The build file gets each test dependency it doesn't name as a new, marked line, and keeps every line it had.
class BuildFileTest {

    private static final String H2 = "com.h2database:h2:2.5.252";
    private static final String PLAYWRIGHT = "com.microsoft.playwright:playwright:1.65.2";
    private static final List<String> NEEDED = Arrays.asList(H2, PLAYWRIGHT);
    private static final String GRADLE = "plugins { java }\ndependencies {\n    runtimeOnly(\"com.h2database:h2\")\n}";
    private static final String POM = "<project>\n  <dependencyManagement>\n    <dependencies>\n"
            + "      <dependency><artifactId>playwright</artifactId></dependency>\n    </dependencies>\n"
            + "  </dependencyManagement>\n  <dependencies>\n    <!-- </dependencies> in a comment -->\n"
            + "    <dependency>\n      <artifactId>h2</artifactId>\n    </dependency>\n  </dependencies>\n"
            + "</project>\n";

    private static File project(final Path folder, final String name, final String text) throws IOException {
        TextFiles.write(folder.resolve(name).toFile(), text);
        return folder.toFile();
    }

    @Test
    void aGradleFileGetsABlockOfItsOwnWithOnlyWhatItLacks(@TempDir final Path folder) throws IOException {
        final File project = project(folder, "build.gradle.kts", GRADLE);

        final String row = BuildFile.add(project, NEEDED, project);

        assertAll(
                () -> assertThat(row).startsWith("[+] ").endsWith("each marked as airgap's: " + PLAYWRIGHT),
                () -> assertThat(TextFiles.read(new File(project, "build.gradle.kts"))).isEqualTo(GRADLE
                        + "\n\ndependencies {\n    testImplementation(\"" + PLAYWRIGHT + "\") // " + BuildFile.MARK
                        + "\n}\n"),
                () -> assertThat(BuildFile.add(project, NEEDED, project)).startsWith("[=] "));
    }

    @Test
    void aPomGetsEachDependencyBeforeTheEndOfItsOwnDependencies(@TempDir final Path folder) throws IOException {
        final File project = project(folder, "pom.xml", POM);

        BuildFile.add(project, NEEDED, project);

        final String added = "    <dependency> <!-- " + BuildFile.MARK + " -->\n"
                + "      <groupId>com.microsoft.playwright</groupId>\n      <artifactId>playwright</artifactId>\n"
                + "      <version>1.65.2</version>\n      <scope>test</scope>\n    </dependency>\n";
        assertThat(TextFiles.read(new File(project, "pom.xml")))
                .isEqualTo(POM.replace("  </dependencies>\n</project>", added + "  </dependencies>\n</project>"));
    }

    @Test
    void aPomWithNoDependenciesGetsThemAndKeepsItsLineEndings() {
        assertAll(
                () -> assertThat(PomLines.added("<project>\r\n  <name>orders</name>\r\n</project>\r\n",
                        Arrays.asList(H2))).startsWith("<project>\r\n  <name>orders</name>\r\n  <dependencies>\r\n"
                        + "    <dependency> <!-- ").endsWith("    </dependency>\r\n  </dependencies>\r\n</project>\r\n")
                        .doesNotContain("\r\r"),
                () -> assertThat(PomLines.added("<project><dependencies></dependencies></project>", NEEDED))
                        .as("a line would have to change").isNull());
    }

    @Test
    void withoutApplyTheChangedFileGoesBesideTheOthersAndTheBuildFileIsLeft(@TempDir final Path folder)
            throws IOException {
        final File project = project(folder, "build.gradle", GRADLE);
        final File forTesting = new File(project, "build/for-testing");

        final String row = BuildFile.add(project, NEEDED, forTesting);

        assertAll(
                () -> assertThat(row).contains(new File(forTesting, "build.gradle.proposed").getPath()),
                () -> assertThat(TextFiles.read(new File(project, "build.gradle"))).isEqualTo(GRADLE),
                () -> assertThat(TextFiles.read(new File(forTesting, "build.gradle.proposed"))).startsWith(GRADLE)
                        .contains(PLAYWRIGHT),
                () -> assertThat(BuildFile.add(forTesting, NEEDED, forTesting)).startsWith("[-] no build file in "));
    }
}
