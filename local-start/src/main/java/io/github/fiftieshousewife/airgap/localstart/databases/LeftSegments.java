package io.github.fiftieshousewife.airgap.localstart.databases;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The shared memory segments that Postgres servers which are gone left behind, on this machine, and their removal.
 * Postgres frees its segment only when it stops cleanly, and macOS allows 32 in all, so a few servers killed in tests
 * stop every later server from starting. A segment is taken as a dead server's when this user owns it, nothing is
 * attached to it, and its key is one Postgres makes: its port times 1000, plus a small number. A running server always
 * has its own process attached. {@code ipcs} lists the segments; its columns differ between macOS and Linux, so each
 * is found by its header.
 */
public final class LeftSegments {

    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final long LOWEST_KEY = 1_000L;
    private static final long HIGHEST_KEY = 65_535_999L;
    private static final List<String> ID_COLUMNS = Arrays.asList("id", "shmid");

    private LeftSegments() {
    }

    /** Removes each segment a dead Postgres server left; does nothing where {@code ipcs} can't be run. */
    public static void removeAll() {
        try {
            for (final String segment : deadServers(listed(), System.getProperty("user.name"))) {
                SharedMemory.output("ipcrm", "-m", segment);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    // The ids of the segments in ipcs's listing that a dead Postgres server of the user's left
    static List<String> deadServers(final List<String> listing, final String user) {
        final List<String> header = headerOf(listing);
        if (header.isEmpty()) {
            return Collections.emptyList();
        }
        return listing.stream().map(line -> Arrays.asList(SPACES.split(line.trim())))
                .filter(row -> isDeadServers(row, header, user)).map(row -> row.get(idColumnOf(header)))
                .collect(Collectors.toList());
    }

    // A row this user owns, with nothing attached and a key Postgres makes; a header or a short line is none
    private static boolean isDeadServers(final List<String> row, final List<String> header, final String user) {
        final int owner = header.indexOf("owner");
        final int attached = header.indexOf("nattch");
        final int key = header.indexOf("key");
        final int last = Collections.max(Arrays.asList(owner, attached, key, idColumnOf(header)));
        return row.size() > last && user.equals(row.get(owner)) && "0".equals(row.get(attached))
                && isPostgresKey(row.get(key));
    }

    // The column names, lower-case, of the line that names the id, key, owner and attached columns; empty if none does
    private static List<String> headerOf(final List<String> listing) {
        return listing.stream().map(line -> Arrays.asList(SPACES.split(line.trim().toLowerCase(Locale.ROOT))))
                .filter(names -> names.contains("key") && names.contains("owner") && names.contains("nattch")
                        && idColumnOf(names) >= 0)
                .findFirst().orElse(Collections.emptyList());
    }

    private static int idColumnOf(final List<String> names) {
        return ID_COLUMNS.stream().mapToInt(names::indexOf).filter(at -> at >= 0).findFirst().orElse(-1);
    }

    private static boolean isPostgresKey(final String key) {
        try {
            final long value = key.startsWith("0x") ? Long.parseLong(key.substring(2), 16) : Long.parseLong(key);
            return value >= LOWEST_KEY && value <= HIGHEST_KEY;
        } catch (NumberFormatException notANumber) {
            return false;
        }
    }

    // macOS lists the attached count only with -a; Linux's -a lists queues and semaphores too
    private static List<String> listed() throws InterruptedException {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("mac")
                ? SharedMemory.output("ipcs", "-m", "-a") : SharedMemory.output("ipcs", "-m");
    }
}
