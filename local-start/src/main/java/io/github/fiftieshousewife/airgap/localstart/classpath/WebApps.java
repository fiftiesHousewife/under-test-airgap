package io.github.fiftieshousewife.airgap.localstart.classpath;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The web apps kept in a project, as folders: each under the build's root that holds a {@code WEB-INF/web.xml}, such
 * as Maven's {@code src/main/webapp} or a server's own admin app in the home it is started from; but none in build
 * output, source control or downloaded packages.
 */
final class WebApps {

    private static final int DEPTH = 8;
    private static final Set<String> PASSED_OVER = new HashSet<>(Arrays.asList("build", "target", "out", ".git",
            ".gradle", ".idea", "node_modules"));

    private WebApps() {
    }

    static List<File> under(final File root) throws IOException {
        final List<File> found = new ArrayList<>();
        if (!root.isDirectory()) {
            return found;
        }
        Files.walkFileTree(root.toPath(), new HashSet<>(), DEPTH, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(final Path folder, final BasicFileAttributes attributes) {
                if (Files.isRegularFile(folder.resolve("WEB-INF/web.xml"))) {
                    found.add(folder.toFile());
                    return FileVisitResult.SKIP_SUBTREE;
                }
                final Path name = folder.getFileName();
                return name != null && PASSED_OVER.contains(name.toString()) ? FileVisitResult.SKIP_SUBTREE
                        : FileVisitResult.CONTINUE;
            }
        });
        return found;
    }
}
