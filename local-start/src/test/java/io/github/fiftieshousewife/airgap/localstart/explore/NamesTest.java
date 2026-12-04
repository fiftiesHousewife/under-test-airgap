package io.github.fiftieshousewife.airgap.localstart.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

// A name's words are split at a change of case, between letters and digits and at anything else, so a word is matched
// whole, whatever the application: add is not in address, nor ban in bank, nor back in feedback. A field confirms
// another when its name is the other's with a word such as confirm or a 2 added.
class NamesTest {

    private static final Set<String> VERBS = new HashSet<>(Arrays.asList("add", "ban", "back", "delete"));

    @Test
    void matchesWholeWordsAndCopiesConfirmedFields() {
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("code", "c0de");
        values.put("codeConfirm", "x");
        values.put("confirm_email", "y");
        values.put("email", "a@example.invalid");
        values.put("address2", "z");
        values.put("repeatInterval", "5");
        Names.copyConfirmed(values, null);
        assertAll(
                () -> assertThat(Names.words("/userDelete2.do")).containsExactly("user", "delete", "2", "do"),
                () -> assertThat(Names.saysAny("/bank/address-book.jsp", VERBS)).isFalse(),
                () -> assertThat(Names.saysAny("sendFeedback", VERBS)).isFalse(),
                () -> assertThat(Names.saysAny("/user-delete.jsp", VERBS)).isTrue(),
                () -> assertThat(Names.saysAny("AddUser", VERBS)).isTrue(),
                () -> assertThat(values).containsEntry("codeConfirm", "c0de")
                        .containsEntry("confirm_email", "a@example.invalid").containsEntry("address2", "z")
                        .containsEntry("repeatInterval", "5"));
    }
}
