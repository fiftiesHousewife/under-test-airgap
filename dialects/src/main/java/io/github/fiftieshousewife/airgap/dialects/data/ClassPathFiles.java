package io.github.fiftieshousewife.airgap.dialects.data;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** A file on the class path, copied where H2 can read it. */
public final class ClassPathFiles {

    private ClassPathFiles() {
    }

    /**
     * @param path the file's path on the context class loader's class path
     * @return a copy of it, deleted when the JVM ends
     * @throws IOException if it isn't on the class path, or can't be copied
     */
    public static File copied(final String path) throws IOException {
        final ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try (InputStream in = loader == null ? null : loader.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("airgap: no " + path + " on the class path");
            }
            final File copy = File.createTempFile("airgap-data-", ".csv");
            copy.deleteOnExit();
            Files.copy(in, copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return copy;
        }
    }
}
