package io.github.fiftieshousewife.airgap.testbench.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import javax.lang.model.SourceVersion;

// The package and class a behaviour's test goes in, for what it tests: the package from its group, an API document's
// tag (Orders as orders) or its handler's class (OwnerController as owner), and the class from its operation, the
// tag's summary (Place an Order as PlaceAnOrder) or the handler's method (ProcessUpdateOwnerForm). With neither, the
// path's first word is the package and the method and path in words the class, numbers left out: GetOwnersEdit for
// /owners/1/edit. So too for an operation whose name runs past a short sentence, such as a summary that lists each
// command a path takes, which would make a file name too long for the file system.
public final class Subject {

    private static final int LONGEST = 60;
    private static final Pattern HANDLER_KIND = Pattern.compile("(Api)?(Controller|Resource|Action|Servlet|Endpoint)$");

    private Subject() {
    }

    // path: its address as grouped (see GroupingPaths); returns owners.ShowOwner
    public static String of(final Map<?, ?> behaviour, final String path) {
        final String group = Values.text(behaviour, "group", "");
        final String operation = Values.text(behaviour, "operation", "");
        final String pack = group.isEmpty() ? Words.ofPackage(path) : packageOf(group);
        final String named = Words.of(operation);
        final String type = !isAName(named) ? Words.of(Values.text(behaviour, "method",
                "GET").toLowerCase(Locale.ROOT)) + Words.ofPathWithoutNumbers(path) : named;
        return pack + "." + (Character.isDigit(type.charAt(0)) ? "The" + type : type);
    }

    // Whether an operation's name, in words, is short enough for a class or a method: not empty, nor a list
    static boolean isAName(final String words) {
        return !words.isEmpty() && words.length() <= LONGEST;
    }

    private static String packageOf(final String group) {
        final String name = Words.of(HANDLER_KIND.matcher(group).replaceFirst("")).toLowerCase(Locale.ROOT);
        return name.isEmpty() || SourceVersion.isKeyword(name) || Character.isDigit(name.charAt(0))
                ? "the" + name : name;
    }
}
