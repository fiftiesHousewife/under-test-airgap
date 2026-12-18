package io.github.fiftieshousewife.airgap.agent.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.agent.requests.ServedRequests;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("Each comparison is kept with which comparison of its method it is, so two on one line are told apart")
class ComparisonSitesTest {

    private static final Pattern SITE = Pattern.compile(
            "\"at\":\"[^\"]*Product\\.checked:(\\d+)\",\"comparison\":(\\d+),\"kind\":\"(\\w+)\"");

    static {
        ServedRequests.whenEnded(Comparisons::ended);
    }

    @TempDir
    Path folder;

    @Test
    @DisplayName("A branch on a getter and a null check on one line are kept at one line, as two comparisons")
    void keepsTwoComparisonsOnOneLineApart() throws IOException, ReflectiveOperationException {
        final List<String> sites = ProductCalls.comparisonsOf(folder, (product, made) ->
                        product.getMethod("checked", String.class).invoke(made, (Object) null)).stream()
                .map(SITE::matcher)
                .filter(Matcher::find)
                .map(site -> String.format(Locale.ROOT, "line %s, comparison %s, %s", site.group(1), site.group(2),
                        site.group(3)))
                .collect(Collectors.toList());

        assertThat(sites).containsExactly("line 68, comparison 0, branch", "line 68, comparison 1, null");
    }
}
