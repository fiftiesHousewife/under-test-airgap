package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The words of a name as an application writes it, split at a change of case (orderId), between letters and digits
// (line2) and at anything else (confirm_email, /order-delete.jsp), so a word is matched whole: add is not found in
// address, nor ban in bank. And what a route's words say it does: delete or create, which the settings' values (a
// login's) are kept from, so the explorer never deletes or locks out the user it logs in as, nor makes it again; and
// delete, which waits until every other route has been tried and is sent no more once it has a 2xx, as the row it
// would delete next may be one another route needs.
final class Words {

    private static final Pattern BOUNDARY = Pattern.compile(
            "(?<=\\p{Ll})(?=\\p{Lu})|(?<=\\p{L})(?=\\p{N})|(?<=\\p{N})(?=\\p{L})|[^\\p{L}\\p{N}]+");
    private static final Set<String> DESTROYING = new HashSet<>(Arrays.asList("delete", "del", "remove", "purge",
            "drop", "destroy", "clear", "erase", "wipe"));
    private static final Map<String, Boolean> SAYS_DESTROYING = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> SAYS_NOT_FOR_SETTINGS = new ConcurrentHashMap<>();
    private static final List<String> SECRETS = Arrays.asList("password", "passwd", "pwd");
    private static final Set<String> NOT_FOR_SETTINGS = new HashSet<>(Arrays.asList("delete", "del", "remove", "lock",
            "disable", "ban", "kick", "purge", "drop", "destroy", "create", "add", "new", "insert", "register",
            "signup"));

    private Words() {
    }

    // Its words, in lower case
    static List<String> of(final String name) {
        return Arrays.stream(BOUNDARY.split(name)).filter(word -> !word.isEmpty())
                .map(word -> word.toLowerCase(Locale.ROOT)).collect(Collectors.toList());
    }

    // Whether any of its words is one of these
    static boolean saysAny(final String name, final Set<String> these) {
        return of(name).stream().anyMatch(these::contains);
    }

    // Whether its path or button says it deletes, removes, locks, creates, adds or the like
    static boolean notForSettings(final Route route) {
        return SAYS_NOT_FOR_SETTINGS.computeIfAbsent(route.getUrl().getPath() + " " + route.getButton(),
                text -> saysAny(text, NOT_FOR_SETTINGS));
    }

    // Whether it sends a password other than as a GET, as a user's update does: sent to a row that was there, such as
    // the user the explorer signs in as, it may lock the explorer out
    static boolean setsAPassword(final Route route) {
        return !"GET".equals(route.getMethod()) && route.getFields().keySet().stream()
                .map(name -> name.toLowerCase(Locale.ROOT)).anyMatch(name -> SECRETS.stream().anyMatch(name::contains));
    }

    // Whether it is a DELETE, or its path or button says it deletes, removes, clears or the like; each path and
    // button's words are split once, since the explorer asks of every route each time it chooses one
    static boolean destroyedOnce(final Route route) {
        return route.getAnswered() > 0 && destroys(route);
    }

    static boolean destroys(final Route route) {
        return "DELETE".equals(route.getMethod()) || SAYS_DESTROYING.computeIfAbsent(route.getUrl().getPath() + " "
                + route.getButton(), text -> saysAny(text, DESTROYING));
    }

    // A foundation run gathers the SQL for the prerequisite map: creates and updates, three tries each at most, and
    // reads of one row by an id in the path, whose lookup pairs its table with the create on its path
    static boolean isSentInAFoundationRun(final Route route) {
        final String method = route.getMethod();
        return "POST".equals(method) || "PUT".equals(method)
                || "GET".equals(method) && !Urls.unfilled(route.getUrl().getPath()).isEmpty();
    }
}
