package io.github.fiftieshousewife.airgap.localstart.databases;

import java.io.File;
import java.io.IOException;
import java.util.List;

/** Fetches the jars a stand-in server runs on, through the build's own repositories, as the build tool fetches. */
public interface ServerLibraries {

    /**
     * @param coordinates each library, as group:artifact:version, fetched with what it depends on
     * @param leftOut a group none of what they depend on is fetched from, as Zonky's binaries for other machines
     * @return the jars
     * @throws IOException if they can't be fetched
     */
    List<File> fetch(List<String> coordinates, String leftOut) throws IOException;

    /** @return libraries for a build that can't fetch any, which says so */
    static ServerLibraries none() {
        return (coordinates, ignoredLeftOut) -> {
            throw new IOException("this build can't fetch " + coordinates);
        };
    }
}
