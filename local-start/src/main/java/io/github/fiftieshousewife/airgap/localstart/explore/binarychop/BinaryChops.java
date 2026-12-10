package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Each route's binary chop, by the route's key: how the explorer finds the optional fields a request needs when a 400
 * to a route with no 2xx makes no correction. It sends half the items it left out at once, keeps the half that changes
 * the response, and halves that again, so 25 items take about five tries. Each try of a chop counts as progress.
 */
public final class BinaryChops {

    private static final int BAD_REQUEST = 400;
    private final Map<String, BinaryChop> chops = new HashMap<>();

    /**
     * Starts a chop for the route after a 400, unless one is on; two items at least.
     *
     * @param items the optional fields the stuck try didn't send, each with the rest of its item of an array or object
     * @param status the stuck try's status, as the chop compares its tries' responses with it, and the body below
     */
    public void start(final String route, final List<List<String>> items, final Map.Entry<Integer, String> status) {
        if (status.getKey() == BAD_REQUEST && items.size() > 1 && !isOn(route)) {
            chops.put(route, new BinaryChop(items, status.getKey(), status.getValue()));
        }
    }

    /** @return whether the route's tries are a chop's, which change no field from its best */
    public boolean isOn(final String route) {
        return chops.containsKey(route) && chops.get(route).isOn();
    }

    /** @return whether the route's next try adds the field, as part of a chop's half */
    public boolean adds(final String route, final String field) {
        return isOn(route) && chops.get(route).adding().contains(field);
    }

    /**
     * Notes the response to the route's try.
     *
     * @param response the try's status and body
     * @param faulted whether the response faults a field, as one it names for a value it can't read
     * @return the fields of the item found, which changed the response alone; none until then
     */
    public List<String> after(final String route, final Map.Entry<Integer, String> response,
            final Predicate<String> faulted) {
        return chops.containsKey(route) ? chops.get(route).after(response.getKey(), response.getValue(), faulted)
                : Collections.<String>emptyList();
    }
}
