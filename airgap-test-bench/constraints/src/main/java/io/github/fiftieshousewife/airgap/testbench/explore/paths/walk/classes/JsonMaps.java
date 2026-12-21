package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A JSON object read through its view as a map, as Gson's asMap() gives: map.get(name) is its member. */
public final class JsonMaps {

    private static final Map<String, String> MEMBER_READS = reads();

    private JsonMaps() {
    }

    /** @return the member a map call on a JSON object's map view reads, or null where the call is no such read */
    public static BodyRead read(final Term receiver, final String name, final List<Term> arguments) {
        final Term object = objectOf(receiver);
        return object != null && MEMBER_READS.containsKey(name) && arguments.size() == 1
                ? new BodyRead(arguments.get(0), object, MEMBER_READS.get(name))
                : null;
    }

    // The JSON object a map view was taken of
    private static Term objectOf(final Term t) {
        if (!(t instanceof CallTo)) {
            return null;
        }
        final CallTo c = (CallTo) t;
        return "asMap".equals(c.getName()) && c.getOwner().startsWith("com/google/gson/Json") ? c.getReceiver() : null;
    }

    private static Map<String, String> reads() {
        final Map<String, String> reads = new HashMap<>();
        reads.put("get", "get");
        reads.put("containsKey", "has");
        return reads;
    }
}
