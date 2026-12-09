package io.github.fiftieshousewife.airgap.localstart.explore.enums;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// The JDK's message when Enum.valueOf is given a name it doesn't hold, as an application logs it during a request:
// bare, as a stack trace's first line, or inside a framework's message, as Spring's "with root cause" line
class EnumRejectionsTest {

    private static final String STACK_TRACE = "java.lang.IllegalArgumentException: No enum constant"
            + " example.app.calendar.EntityType.AGNIZP\n"
            + "\tat java.base/java.lang.Enum.valueOf(Enum.java:293)\n"
            + "\tat example.app.calendar.EntityType.valueOf(EntityType.java:26)\n";
    private static final String WRAPPED = "Servlet.service() for servlet [app] threw exception [Request processing"
            + " failed: java.lang.IllegalArgumentException: No enum constant example.app.calendar.EntityType.1] with"
            + " root cause\n";

    @Test
    void readsTheFieldWhoseValueAnEnumDoesntHoldIgnoringCase() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("entityType", "agnizp");
        sent.put("entityId", "7");
        assertThat(EnumRejections.of(STACK_TRACE, sent))
                .containsExactly(Map.entry("entityType", "example.app.calendar.EntityType"));
    }

    @Test
    void readsTheMessageInsideAFrameworksAndEveryFieldThatSentTheValue() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("entityType", "1");
        sent.put("entityId", "1");
        sent.put("limit", "10");
        assertThat(EnumRejections.of(WRAPPED, sent)).containsOnly(
                Map.entry("entityType", "example.app.calendar.EntityType"),
                Map.entry("entityId", "example.app.calendar.EntityType"));
    }

    @Test
    void readsNothingFromOtherErrorsOrForAValueNotSent() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("entityType", "groups");
        sent.put("name", "");
        assertAll(
                () -> assertThat(EnumRejections.of(STACK_TRACE, sent)).isEmpty(),
                () -> assertThat(EnumRejections.of("java.lang.NullPointerException: limit is null\n", sent))
                        .isEmpty(),
                () -> assertThat(EnumRejections.of("No enum constant example.app.Kind.\n", sent)).isEmpty());
    }
}
