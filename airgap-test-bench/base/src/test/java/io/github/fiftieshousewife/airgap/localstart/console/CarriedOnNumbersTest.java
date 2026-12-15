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
        assertThat(lines.stream().filter(line -> line.startsWith("-- launch ")).map(line -> line.split(" ")[2]))
                .containsExactly("1", "2", "3", "4");
    }
}
