package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Opaque;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.time.LocalDate;
import java.util.Map;

// A method run's answer as a value: a JSON value as itself, a date as a date, an object that can't be sent back as an
// opaque value, a failure as what was thrown; undecided when the method couldn't be run
final class Answers {

    private Answers() {
    }

    static Value of(final Map<String, Object> answer) {
        if (answer.containsKey("value")) {
            return Value.of(answer.get("value"));
        }
        if (answer.containsKey("date")) {
            return Value.of(LocalDate.parse(String.valueOf(answer.get("date"))));
        }
        if (answer.containsKey("object")) {
            return Value.of(new Opaque(String.valueOf(answer.get("object")), String.valueOf(answer.get("text"))));
        }
        return answer.containsKey("threw") ? Value.of(new Thrown(String.valueOf(answer.get("threw"))))
                : Value.undecided();
    }
}
