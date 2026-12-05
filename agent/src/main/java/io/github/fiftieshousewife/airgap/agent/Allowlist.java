package io.github.fiftieshousewife.airgap.agent;

import io.github.fiftieshousewife.airgap.agent.text.Ascii;
import io.github.fiftieshousewife.airgap.agent.text.FileNames;
import io.github.fiftieshousewife.airgap.agent.text.Prefixes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Stand-ins that may be reached: {@code host} (any port), {@code host:port}, {@code process:name} for a program (its
 * file name or full path), {@code native:name} for a native library (see {@link LibraryNames}),
 * {@code tibrv:service} for a TIBCO Rendezvous service, or {@code unix:path} for a Unix socket, such as
 * {@code unix:docker.sock} (its file name or full path), or {@code file:path} for a file read that a fresh checkout
 * wouldn't have (its file name, its path from the build's root or its full path); each exactly, or with {@code *}
 * wildcards (for hosts, see {@link HostEntries}). Names are compared without regard to case. The machine itself is
 * always allowed, and isn't listed here.
 * Nothing allows a test to end the JVM. File writes are allowed by folder, in the settings file's
 * {@code write_folders}, not here.
 */
public final class Allowlist {

    private static final String PROCESS = "process:";
    private static final String NATIVE = "native:";
    private static final String RENDEZVOUS = "tibrv:";
    private static final String UNIX_SOCKET = "unix:";
    private static final String FILE = "file:";
    private static final List<String> NOT_HOSTS = Collections.unmodifiableList(Arrays.asList(PROCESS, NATIVE,
            RENDEZVOUS, UNIX_SOCKET, FILE));
    private static final Map<Kind, String> NAMED_BY_PREFIX = namedByPrefix();

    private final List<String> entries;

    /**
     * Lower-cases and trims each entry, and checks each host entry's wildcard.
     *
     * @param entries its entries, as the settings or a test give them
     * @throws IllegalArgumentException for a host entry whose {@code *} would match nearly any host
     */
    public Allowlist(final List<String> entries) {
        final List<String> lower = new ArrayList<>();
        for (final String entry : entries) {
            final String each = Ascii.lowerCase(entry.trim());
            if (isHostEntry(each)) {
                HostEntries.check(each);
            }
            lower.add(each);
        }
        this.entries = Collections.unmodifiableList(lower);
    }

    /**
     * Whether a call may go ahead.
     *
     * @param kind the kind of call
     * @param target what it tried to reach
     * @return true if an entry allows it
     */
    public boolean allows(final Kind kind, final Target target) {
        if (kind == Kind.EXIT || kind == Kind.FILE_WRITE) {
            return false;
        }
        for (final String entry : entries) {
            if (matches(kind, entry, target)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matches(final Kind kind, final String entry, final Target target) {
        final String name = Ascii.lowerCase(target.getName());
        if (kind == Kind.PROCESS) {
            return isProgram(entry, name);
        }
        if (kind == Kind.NATIVE_LIBRARY) {
            return entry.startsWith(NATIVE) && LibraryNames.matches(entry.substring(NATIVE.length()), name);
        }
        if (NAMED_BY_PREFIX.containsKey(kind)) {
            return isNamedByPrefix(kind, entry, name);
        }
        return isHost(entry, name, target.getPort());
    }

    private static Map<Kind, String> namedByPrefix() {
        final Map<Kind, String> prefixes = new EnumMap<>(Kind.class);
        prefixes.put(Kind.TIBCO_RV, RENDEZVOUS);
        prefixes.put(Kind.UNIX_SOCKET, UNIX_SOCKET);
        prefixes.put(Kind.FILE_READ, FILE);
        return Collections.unmodifiableMap(prefixes);
    }

    // A Rendezvous service, matched by its name; a Unix socket or a file read, by its file name or path.
    private static boolean isNamedByPrefix(final Kind kind, final String entry, final String name) {
        final String prefix = NAMED_BY_PREFIX.get(kind);
        if (!entry.startsWith(prefix)) {
            return false;
        }
        final String allowed = entry.substring(prefix.length());
        return kind == Kind.TIBCO_RV ? LibraryNames.wildcardMatch(allowed, name) : isPath(allowed, name);
    }

    private static boolean isProgram(final String entry, final String program) {
        if (!entry.startsWith(PROCESS)) {
            return false;
        }
        final String allowed = entry.substring(PROCESS.length());
        return isPath(allowed, program) || LibraryNames.wildcardMatch(allowed + ".exe", FileNames.of(program));
    }

    // Whether an entry names a file, by its file name or its full path.
    private static boolean isPath(final String allowed, final String path) {
        return LibraryNames.wildcardMatch(allowed, FileNames.of(path)) || LibraryNames.wildcardMatch(allowed, path);
    }

    private static boolean isHost(final String entry, final String host, final int port) {
        return isHostEntry(entry) && HostEntries.matches(entry, host, port);
    }

    private static boolean isHostEntry(final String entry) {
        return !Prefixes.startsWithAny(entry, NOT_HOSTS);
    }

    /** @return the entries, in lower case */
    public List<String> getEntries() {
        return entries;
    }
}
