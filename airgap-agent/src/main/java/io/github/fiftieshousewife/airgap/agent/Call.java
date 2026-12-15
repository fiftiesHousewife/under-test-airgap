package io.github.fiftieshousewife.airgap.agent;

import io.github.fiftieshousewife.airgap.agent.settings.Mode;
import io.github.fiftieshousewife.airgap.agentapi.text.Secrets;
import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;

/**
 * One risky call, as the report records it: one line of {@code schema/airgap-report.schema.json}: what it reached,
 * how it ended, the thread it was made on and what's known of the test behind it. In {@link Mode#LOG} it also has the
 * time and the target's detail.
 */
@Getter(AccessLevel.PACKAGE)
@Builder
public final class Call {

    @NonNull
    private final Kind kind;
    @NonNull
    private final String target;
    @NonNull
    @Getter private final String outcome;
    private final String allowedBy;
    private final String proxy;
    private final String redirectedTo;
    private final String settingName;
    private final String settingFrom;
    private final List<String> profiles;
    private final boolean springStartUp;
    @NonNull
    private final String run;
    @NonNull
    private final String javaVersion;
    private final String test;
    private final String testThread;
    private final List<String> testTags;
    private final String startedDuringTest;
    private final String startedDuringThread;
    private final List<String> testsRunning;
    @NonNull
    private final String caller;
    private final String time;
    private final String thread;
    private final String detail;
    @Builder.Default
    private final List<String> stack = Collections.emptyList();

    private Json startedDuring() {
        return startedDuringTest == null ? null
                : new Json().field("test", startedDuringTest).field("thread", startedDuringThread);
    }

    private Json setting() {
        return settingName == null ? null : new Json().field("name", settingName).field("from", settingFrom);
    }

    // Returns the call as one line of JSON, without a line ending.
    String toJson() {
        final Json json = new Json()
                .field("kind", kind.getReportName())
                .field("target", Secrets.removedFrom(target))
                .field("outcome", outcome)
                .field("allowed_by", allowedBy)
                .field("proxy", Secrets.removedFrom(proxy))
                .field("redirected_to", redirectedTo)
                .field("detail", Secrets.removedFrom(detail))
                .field("time", time)
                .field("thread", thread)
                .object("run", new Json().field("kind", run).field("java_version", javaVersion));
        return withTest(json)
                .field("caller", caller)
                .object("setting", setting())
                .array("profiles", profiles)
                .flag("spring_start_up", springStartUp)
                .array("stack", stack)
                .toString();
    }

    private Json withTest(final Json json) {
        return json.field("test", test)
                .field("test_thread", testThread)
                .array("test_tags", testTags)
                .object("thread_started_during", startedDuring())
                .array("tests_running", testsRunning);
    }
}
