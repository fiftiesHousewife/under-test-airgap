package io.github.fiftieshousewife.airgap.localstart.explore.optionalcheck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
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
        check.after(Answer.of(400), Collections.emptyMap(), NAMED);
        final boolean dueAfterA400 = check.isDue();
        check.after(Answer.of(200), success(), NAMED);
        final boolean due = check.isDue();
        final Optional<Map<String, String>> sent = check.take();
        check.after(Answer.of(200), sent.orElse(Collections.emptyMap()), NAMED);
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
        check.after(Answer.of(200), success(), NAMED);
        check.after(Answer.of(400, missing("addressTypeId")), check.take().orElse(Collections.emptyMap()), NAMED);
        check.after(Answer.of(200), success(), NAMED);
        assertAll(
                () -> assertThat(check.isNeeded("addressTypeId")).isTrue(),
                () -> assertThat(check.isDue()).isFalse(),
                () -> assertThat(OptionalCheck.named(null, NAMED)).isEmpty());
    }

    @Test
    void checksAFieldFoundNeededAfterTheFirst2xx() {
        final OptionalCheck check = new OptionalCheck();
        check.after(Answer.of(200), success(), Collections.emptyList());
        final boolean dueBefore = check.isDue();
        check.after(Answer.of(200), success(), NAMED);
        assertAll(
                () -> assertThat(dueBefore).isFalse(),
                () -> assertThat(check.take().orElse(Collections.emptyMap())).containsExactly(entry("type", "1")));
    }

    @Test
    void sendsTheFirstSuccessWithoutTheFieldAsTheGeneratedTestDoesNotALaterSmallerOne() {
        final OptionalCheck check = new OptionalCheck();
        check.after(Answer.of(200), success(), Collections.emptyList());
        check.after(Answer.of(200), Collections.singletonMap("addressTypeId", "805"), NAMED);
        assertThat(check.take().orElse(Collections.emptyMap())).containsExactly(entry("type", "1"));
    }

    // A last name needed only with a first: each left out alone gets a 400, both together a 2xx, as the generated
    // test sends; a field the first 2xx didn't send isn't needed
    @Test
    void leavesOutEveryFieldFoundNeededTogetherAndNeedsNoneTheFirst2xxDidntSend() {
        final Map<String, String> first = new LinkedHashMap<>();
        first.put("externalId", "x1");
        first.put("firstname", "Ann");
        first.put("lastname", "Lee");
        final OptionalCheck check = new OptionalCheck();
        check.after(Answer.of(200), first, Collections.emptyList());
        check.after(Answer.of(400), Collections.emptyMap(), Collections.singletonList("lastname"));
        check.after(Answer.of(400, missing("lastname")), check.take().orElse(Collections.emptyMap()),
                Collections.singletonList("lastname"));
        final List<String> both = Arrays.asList("lastname", "firstname", "activationDate");
        check.after(Answer.of(400), Collections.emptyMap(), both);
        final Map<String, String> together = check.take().orElse(Collections.emptyMap());
        check.after(Answer.of(200), together, both);
        assertAll(
                () -> assertThat(together).containsExactly(entry("externalId", "x1")),
                () -> assertThat(check.isNeeded("firstname")).isFalse(),
                () -> assertThat(check.isNeeded("activationDate")).isFalse());
    }

    // A 404 for a row deleted since the first 2xx shows nothing about the field left out
    @Test
    void needsNoFieldWhoseCheckGotNeitherA2xxNorA400() {
        assertThat(isNeededAfterItsCheckGot(Answer.of(404))).isFalse();
    }

    // A 400 naming a field the check didn't leave out shows the data changed since the first 2xx, not that the
    // application needs the field left out
    @Test
    void needsNoFieldWhoseCheckGotA400NamingAnotherField() {
        assertThat(isNeededAfterItsCheckGot(Answer.of(400, missing("activationDate")))).isFalse();
    }

    @Test
    void needsAFieldWhoseCheckGotA400NamingIt() {
        assertThat(isNeededAfterItsCheckGot(Answer.of(400, missing("lastname")))).isTrue();
    }

    private static boolean isNeededAfterItsCheckGot(final Answer answer) {
        final List<String> named = Collections.singletonList("lastname");
        final OptionalCheck check = new OptionalCheck();
        check.after(Answer.of(200), Collections.singletonMap("lastname", "Lee"), Collections.emptyList());
        check.after(Answer.of(400), Collections.emptyMap(), named);
        check.after(answer, check.take().orElse(Collections.emptyMap()), named);
        return check.isNeeded("lastname");
    }

    private static String missing(final String field) {
        return "{\"errors\":[{\"parameterName\":\"" + field + "\",\"defaultUserMessage\":\"The parameter `"
                + field + "` is mandatory.\"}]}";
    }
}
