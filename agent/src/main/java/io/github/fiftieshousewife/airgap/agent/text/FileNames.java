package io.github.fiftieshousewife.airgap.agent.text;

/** The file name at the end of a path, after its last {@code /} or {@code \}, whichever system wrote the path. */
public final class FileNames {

    private FileNames() {
    }

    /**
     * @param path a path, or a file name alone
     * @return what follows the path's last separator; the whole path if it has none
     */
    public static String of(final String path) {
        return path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1);
    }
}
