package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.TestApplications;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.LendingDatabase;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.IntStream;

// The tries the explorer logged exploring the lending API with its database served, each route's as its status and
// the address it ended at, and the place of each in the order sent
final class ExploredTries {

    private final Path folder;
    private final List<String> sent = new ArrayList<>();
    private final List<String> requestIds = new ArrayList<>();
    private final Map<String, List<String>> byRoute = new TreeMap<>();

    private ExploredTries(final Path folder, final List<Map<?, ?>> lines) {
        this.folder = folder;
        lines.forEach(line -> {
            final String route = String.format(Locale.ROOT, "%s %s", line.get("method"), line.get("path"));
            sent.add(route);
            requestIds.add(String.valueOf(line.get("request_id")));
            byRoute.computeIfAbsent(route, ignored -> new ArrayList<>()).add(String.format(Locale.ROOT, "%d %s",
                    ((Number) line.get("status")).intValue(), line.get("ended_at")));
        });
    }

    static ExploredTries of(final LendingApi api, final Path folder) throws IOException, InterruptedException {
        final LendingDatabase database = LendingDatabase.served(api.databaseName(), folder);
        try {
            TestApplications.explore(folder, null, api);
        } finally {
            database.stop();
        }
        return new ExploredTries(folder, TestApplications.tries(folder));
    }

    Set<String> routes() {
        return byRoute.keySet();
    }

    // The id each try was sent with, in the order sent
    List<String> ids() {
        return requestIds;
    }

    List<String> of(final String route) {
        return byRoute.getOrDefault(route, List.of());
    }

    // Where in the order sent the route was first tried; past every try if it wasn't
    int firstAt(final String route) {
        final int at = sent.indexOf(route);
        return at < 0 ? sent.size() : at;
    }

    // Where in the order sent the route first got a 2xx; past every try if it got none
    int firstSuccessAt(final String route) {
        final List<String> tried = of(route);
        final List<Integer> at = IntStream.range(0, sent.size())
                .filter(index -> sent.get(index).equals(route))
                .boxed()
                .toList();
        return IntStream.range(0, tried.size())
                .filter(index -> isSuccess(tried.get(index)))
                .mapToObj(at::get)
                .findFirst()
                .orElse(sent.size());
    }

    // The summary the explorer's log ends with
    Map<?, ?> summary() throws IOException {
        return Files.readAllLines(folder.resolve("explore.jsonl"), StandardCharsets.UTF_8).stream()
                .filter(line -> line.startsWith("{\"summary\""))
                .map(line -> (Map<?, ?>) ((Map<?, ?>) JsonText.parse(line)).get("summary"))
                .findFirst()
                .orElseThrow(IllegalStateException::new);
    }

    // Whether a try, as its status and address, such as "404 /api/loans/1", got a 2xx
    static boolean isSuccess(final String tried) {
        return tried.startsWith("2");
    }

    static List<String> afterTheFirstSuccess(final List<String> tries) {
        final int first = tries.stream().filter(ExploredTries::isSuccess).findFirst().map(tries::indexOf).orElse(-1);
        return first < 0 ? List.of() : tries.subList(first + 1, tries.size());
    }

    @Override
    public String toString() {
        return byRoute.toString();
    }
}
