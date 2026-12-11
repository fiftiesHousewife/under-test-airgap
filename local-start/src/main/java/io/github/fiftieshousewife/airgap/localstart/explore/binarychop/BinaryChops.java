package io.github.fiftieshousewife.airgap.localstart.explore.binarychop;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Each route's binary chop, by the route's key: how the explorer finds the optional fields a request needs when a 400
 * to a route with no 2xx makes no correction. It sends half the items it left out at once, keeps the half that changes
 * the response, and halves that again, so 25 items take about five tries. Each try of a chop counts as progress.
 */
public final class BinaryChops {

    private static final int BAD_REQUEST = 400;
    private final Map<String, BinaryChop> chops = new HashMap<>();
    private final Map<String, CoverageChop> covering = new HashMap<>();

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

    /**
     * Starts the route's coverage chop after its first 2xx, once a route: each try adds a group of the optional fields
     * no try sent, so the request's SQL shows the column each fills.
     *
     * @param items the optional fields the try didn't send, each with the rest of its item of an array or object
     * @param status the try's status: only a 2xx starts the chop
     */
    public void cover(final String route, final List<List<String>> items, final int status) {
        if (status / 100 == 2) {
            covering.computeIfAbsent(route, key -> new CoverageChop(items));
        }
    }

    /** @return whether the route's tries are a chop's, which change no field from its best */
    public boolean isOn(final String route) {
        return chops.containsKey(route) && chops.get(route).isOn() || isCovering(route);
    }

    /** @return whether the route's next try adds the field, as part of a chop's half or group */
    public boolean adds(final String route, final String field) {
        final BinaryChop chop = chops.get(route);
        return chop != null && chop.isOn() ? chop.adding().contains(field)
                : isCovering(route) && covering.get(route).adding().contains(field);
    }

    /** @return the items the route's coverage chop found rejected alone, each with the rest of its item */
    public List<List<String>> rejected(final String route) {
        return settled(route).stream().filter(each -> each.getValue().isEmpty()).map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /** @return the pairs of items the route's coverage chop found each taken alone and rejected together */
    public List<Map.Entry<List<String>, List<String>>> apart(final String route) {
        return settled(route).stream().filter(each -> !each.getValue().isEmpty()).collect(Collectors.toList());
    }

    /**
     * @return the items the route's last try settled as rejected, since the last call: each with the item it is
     *     rejected beside, or none if rejected alone
     */
    public List<Map.Entry<List<String>, List<String>>> settledLately(final String route) {
        return covering.containsKey(route) ? covering.get(route).takeSettled() : Collections.emptyList();
    }

    private List<Map.Entry<List<String>, List<String>>> settled(final String route) {
        return covering.containsKey(route) ? covering.get(route).getSettled() : Collections.emptyList();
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
        final BinaryChop chop = chops.get(route);
        if (isCovering(route) && !(chop != null && chop.isOn())) {
            covering.get(route).after(response.getKey(), faulted);
        }
        return chop != null ? chop.after(response.getKey(), response.getValue(), faulted)
                : Collections.<String>emptyList();
    }

    private boolean isCovering(final String route) {
        return covering.containsKey(route) && covering.get(route).isOn();
    }
}
