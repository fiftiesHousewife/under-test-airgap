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
 * The web apps kept in a project, as folders: each under the build's root, to a depth of eight, that holds a {@code
 * WEB-INF/web.xml}, such as Maven's {@code src/main/webapp} or a web app kept in another folder of the project; but
 * none in build output, source control or downloaded packages below the root, nor in a folder that can't be read.
 */
final class WebApps {

    private static final int DEPTH = 8;
    private static final Set<String> PASSED_OVER = new HashSet<>(Arrays.asList("build", "target", "out", ".git",
            ".gradle", ".idea", "node_modules"));

    private WebApps() {
    }

    static List<File> under(final File root) throws IOException {
        final Finder finder = new Finder(root.toPath());
        if (root.isDirectory()) {
            Files.walkFileTree(root.toPath(), new HashSet<>(), DEPTH, finder);
        }
        return finder.found;
    }

    // Keeps each folder holding a web app's descriptor, and passes over what holds none of the project's own
    private static final class Finder extends SimpleFileVisitor<Path> {

        private final Path start;
        private final List<File> found = new ArrayList<>();

        Finder(final Path start) {
            this.start = start;
        }

        @Override
        public FileVisitResult preVisitDirectory(final Path folder, final BasicFileAttributes attributes) {
            if (Files.isRegularFile(folder.resolve("WEB-INF/web.xml"))) {
                found.add(folder.toFile());
                return FileVisitResult.SKIP_SUBTREE;
            }
            final Path name = folder.getFileName();
            final boolean passedOver = !folder.equals(start) && name != null && PASSED_OVER.contains(name.toString());
            return passedOver ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFileFailed(final Path file, final IOException unread) {
            return FileVisitResult.CONTINUE;
        }
    }
}
