package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TermTextsTest {

    @Test
    @DisplayName("The texts a condition quotes are its constants, whole, however deep, not cut from how it prints")
    void readsEachTextConstantWhole() {
        final CallTo replaced = CallTo.builder()
                .owner("java/lang/String")
                .name("replace")
                .descriptor("(Ljava/lang/CharSequence;Ljava/lang/CharSequence;)Ljava/lang/String;")
                .receiver(new FieldRead("mode", null))
                .arguments(Arrays.asList(new Const(" "), new Const("a \"quoted\" word")))
                .build();
        assertThat(Terms.texts(replaced))
                .containsExactly(" ", "a \"quoted\" word");
    }
}
