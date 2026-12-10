package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// Once a route has a 2xx, the next try sends that success without the fields it was found to need that the document
// marks optional, those found after the 2xx too; a 2xx to it shows the application doesn't need them, a 4xx that it
// does. A route with no API document has no such fields.
class OptionalCheckTest {

    private static final List<String> NAMED = Collections.singletonList("addressTypeId");

    private static Map<String, String> success() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("type", "1");
        sent.put("addressTypeId", "805");
        return sent;
    }

    @Test
    void sendsTheFirstSuccessWithoutTheFieldsAndFindsThemNotNeededOnA2xx() {
        final OptionalCheck check = new OptionalCheck();
        check.after(400, Collections.emptyMap(), NAMED);
        final boolean dueAfterA400 = check.isDue();
        check.after(200, success(), NAMED);
        final boolean due = check.isDue();
        final Optional<Map<String, String>> sent = check.take();
        check.after(200, sent.orElse(Collections.emptyMap()), NAMED);
        assertAll(
                () -> assertThat(dueAfterA400).isFalse(),
                () -> assertThat(due).isTrue(),
                () -> assertThat(sent.orElse(Collections.emptyMap())).containsExactly(entry("type", "1")),
                () -> assertThat(check.isDue()).isFalse(),
                () -> assertThat(check.isNeeded("addressTypeId")).isFalse());
    }

    @Test
    void keepsTheFieldsNeededWhenTheCheckGetsA4xxAndChecksOnlyOnce() {
        final OptionalCheck check = new OptionalCheck();
        check.after(200, success(), NAMED);
        check.after(400, check.take().orElse(Collections.emptyMap()), NAMED);
        check.after(200, success(), NAMED);
        assertAll(
                () -> assertThat(check.isNeeded("addressTypeId")).isTrue(),
                () -> assertThat(check.isDue()).isFalse(),
                () -> assertThat(OptionalCheck.named(null, NAMED)).isEmpty());
    }

    @Test
    void checksAFieldFoundNeededAfterTheFirst2xx() {
        final OptionalCheck check = new OptionalCheck();
        check.after(200, success(), Collections.emptyList());
        final boolean dueBefore = check.isDue();
        check.after(200, success(), NAMED);
        assertAll(
                () -> assertThat(dueBefore).isFalse(),
                () -> assertThat(check.take().orElse(Collections.emptyMap())).containsExactly(entry("type", "1")));
    }

    @Test
    void sendsTheFirstSuccessWithoutTheFieldAsTheGeneratedTestDoesNotALaterSmallerOne() {
        final OptionalCheck check = new OptionalCheck();
        check.after(200, success(), Collections.emptyList());
        check.after(200, Collections.singletonMap("addressTypeId", "805"), NAMED);
        assertThat(check.take().orElse(Collections.emptyMap())).containsExactly(entry("type", "1"));
    }
}
