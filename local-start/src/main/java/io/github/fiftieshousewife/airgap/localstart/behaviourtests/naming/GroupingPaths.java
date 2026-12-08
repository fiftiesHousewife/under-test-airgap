package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The part of each path a test class is grouped by: without the leading parts every longer path shares, such as the
// application's context path, as long as what follows still differs; then without a leading api, rest or version
// part, v1. /ledger-service/api/v1/clients/{clientId} is grouped as /clients/{clientId}, beside
// /ledger-service/actuator/health as /actuator/health.
public final class GroupingPaths {

    private static final Pattern API_PART = Pattern.compile("(?i)api|rest|v\\d+");
    private static final Pattern WORD = Pattern.compile("[A-Za-z][\\w.-]*");

    private final String shared;

    private GroupingPaths(final String shared) {
        this.shared = shared;
    }

    public static GroupingPaths of(final List<String> addresses) {
        final List<List<String>> paths = addresses.stream().map(GroupingPaths::parts).collect(Collectors.toList());
        final List<String> shared = new ArrayList<>();
        while (isSharedBy(paths, shared.size()) && differAfter(paths, shared.size() + 1)) {
            shared.add(partAt(paths, shared.size()));
        }
        return new GroupingPaths("/" + String.join("/", shared));
    }

    public String of(final String address) {
        final String path = shared.length() > 1 && address.startsWith(shared + "/")
                ? address.substring(shared.length()) : address;
        final List<String> parts = parts(path);
        int start = 0;
        while (start < parts.size() - 1 && API_PART.matcher(parts.get(start)).matches()) {
            start++;
        }
        return "/" + String.join("/", parts.subList(start, parts.size()));
    }

    private static List<String> parts(final String address) {
        return Arrays.stream(address.split("\\?", 2)[0].split("/")).filter(part -> !part.isEmpty())
                .collect(Collectors.toList());
    }

    // The part the longer paths share at this depth: a shorter path, such as the root, may not have it
    private static String partAt(final List<List<String>> paths, final int depth) {
        return paths.stream().filter(path -> path.size() > depth + 1).findFirst().map(path -> path.get(depth))
                .orElse("");
    }

    // Whether every path with more after this depth has the same part there, not a parameter: a shorter one, such as a
    // login page outside the context path, doesn't count against it
    private static boolean isSharedBy(final List<List<String>> paths, final int depth) {
        final Set<String> at = paths.stream().filter(path -> path.size() > depth + 1).map(path -> path.get(depth))
                .collect(Collectors.toSet());
        return at.size() == 1 && !at.iterator().next().startsWith("{");
    }

    // Whether at least two words, not numbers or parameters, follow at this depth, to group by
    private static boolean differAfter(final List<List<String>> paths, final int depth) {
        return paths.stream().filter(path -> path.size() > depth).map(path -> path.get(depth))
                .filter(part -> WORD.matcher(part).matches()).distinct().count() > 1;
    }
}
