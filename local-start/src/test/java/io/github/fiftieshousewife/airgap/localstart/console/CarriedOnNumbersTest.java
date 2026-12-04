package io.github.fiftieshousewife.airgap.localstart.console;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CarriedOnNumbersTest {

    @Test
    void numbersANewAttemptsStartsOnFromTheLast() {
        final List<String> lines = new ArrayList<>();
        final Progress numbered = new CarriedOnNumbers(new Steps(lines::add));
        numbered.began(1);
        numbered.began(2);
        numbered.began(1);
        numbered.began(2);
        assertThat(lines).containsExactly("launch 1", "launch 2", "launch 3", "launch 4");
    }
}
