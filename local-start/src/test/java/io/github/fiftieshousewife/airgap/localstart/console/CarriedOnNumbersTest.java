package io.github.fiftieshousewife.airgap.localstart.console;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CarriedOnNumbersTest {

    @Test
    void numbersANewAttemptsStartsOnFromTheLast() {
        final List<String> lines = new ArrayList<>();
        final Progress numbered = new CarriedOnNumbers(new Boxes(lines::add));
        numbered.began(1);
        numbered.began(2);
        numbered.began(1);
        numbered.began(2);
        assertThat(lines).filteredOn(line -> line.startsWith("+- start")).extracting(line -> line.substring(0, 11))
                .containsExactly("+- start 1 ", "+- start 2 ", "+- start 3 ", "+- start 4 ");
    }
}
