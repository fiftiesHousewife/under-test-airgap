package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import java.util.List;
import lombok.Value;

// The first exception a request met, as the agent kept it: the simple names of its class and its causes' classes,
// outermost first; its message and its causes' messages; and how the console shows it
@Value
class Thrown {

    List<String> classes;
    String text;
    String shown;
}
