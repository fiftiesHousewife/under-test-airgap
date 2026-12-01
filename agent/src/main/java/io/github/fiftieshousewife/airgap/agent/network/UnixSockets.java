package io.github.fiftieshousewife.airgap.agent.network;

/**
 * Unix domain sockets that reach further than the machine: a container engine's, such as Docker's or Podman's,
 * whose daemon pulls images from the internet and runs containers that reach any network. They're refused unless
 * allowed, as another machine is; every other Unix socket reaches a program on the machine itself, which is reported.
 */
public final class UnixSockets {

    private static final String[] CONTAINER_ENGINES = {"docker.sock", "podman.sock"};

    private UnixSockets() {
    }

    /**
     * @param path the socket's path
     * @return whether the socket is a container engine's, by its file name, as the engines name them
     */
    public static boolean isContainerEngine(final String path) {
        final String file = path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1);
        for (final String engine : CONTAINER_ENGINES) {
            if (engine.equals(file)) {
                return true;
            }
        }
        return false;
    }
}
