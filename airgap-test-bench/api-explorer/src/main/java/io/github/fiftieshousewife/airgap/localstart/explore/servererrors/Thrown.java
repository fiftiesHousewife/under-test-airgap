package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import java.util.List;
import lombok.Value;

// The first exception a request met, as the agent kept it: the simple names of its class and its causes' classes,
// outermost first; how the console shows it; and its messages, its class and its frame
@Value
class Thrown {

    List<String> classes;
    String shown;
    Fault fault;

    // Its message and its causes' messages
    String getText() {
        return fault.getText();
    }
}
