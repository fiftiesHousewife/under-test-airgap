package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys;

import java.util.Collections;
import java.util.List;
import lombok.Value;

// The method a frame further up was in, by its name, and the parameters of it the null value may have come in by,
// from 0: more than one where the line read several, as a lambda reads the value it captured and the stream's element;
// none where that isn't known, as in a method of the JDK
@Value
class Callee {

    String method;
    List<Integer> parameters;

    static Callee unread(final String method) {
        return new Callee(method, Collections.emptyList());
    }
}
