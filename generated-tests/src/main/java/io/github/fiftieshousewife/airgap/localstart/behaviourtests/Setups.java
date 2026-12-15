package io.github.fiftieshousewife.airgap.localstart.behaviourtests;

import io.github.fiftieshousewife.airgap.localstart.behaviourtests.code.LoginValues;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The requests a test class sends before its tests, each by its place in the order the explorer sent them: the
// sign-in, the first POST with a value the explore settings give that the application took and whose response set a
// cookie, for a test whose own request sends none, so it has the session the explorer had. An application signed in
// to by a header the settings hold has none. A login by a mailed code the explorer found, each test replays before its
// first request (see MailedLoginType). The data each test met it loads itself (see TestMethod).
final class Setups {

    static final String GIVEN_TOKEN = "{given.";
    private static final Pattern NOT_IN_A_WORD = Pattern.compile("[^A-Za-z0-9]+");
    private static final int FIRST_TAKEN = 200;
    private static final int FIRST_REJECTED = 400;
    private static final String SETS_COOKIE = "sets_cookie";

    private final List<?> behaviours;
    private final int signIn;
    private final Set<Integer> used = new TreeSet<>();
    private Map<?, ?> mailedLogin = Collections.emptyMap();

    // behaviours: every behaviour the explorer kept, in the order sent
    Setups(final List<?> behaviours) {
        this.behaviours = behaviours;
        this.signIn = signInOf(behaviours);
    }

    // With the login by a mailed code the explorer wrote in its folder, if it wrote one
    Setups withLoginIn(final File folder) throws IOException {
        mailedLogin = LoginValues.readIn(folder);
        return this;
    }

    // The login, without the explorer's tokens, which a test sends its own in place of
    Optional<Map<?, ?>> login() {
        final Map<Object, Object> login = new LinkedHashMap<>(mailedLogin);
        login.remove(LoginValues.TOKENS_GIVEN);
        return mailedLogin.isEmpty() ? Optional.empty() : Optional.of(login);
    }

    // Adds to the behaviour at that place the places of the requests its test sends first, and each as shown
    void addTo(final Map<Object, Object> behaviour, final int at) {
        final List<Integer> first = of(behaviour, at);
        used.addAll(first);
        behaviour.put(BehaviourTests.SET_UP, first);
        behaviour.put(BehaviourTests.SET_UP_NAMES, first.stream().map(this::nameOf).collect(Collectors.toList()));
    }

    // The constant naming each request a test sends first, by its place: its operation's words, else SIGN_IN
    Map<Integer, String> names() {
        final Map<Integer, String> names = new TreeMap<>();
        used.forEach(place -> names.put(place, nameOf(place)));
        return names;
    }

    private String nameOf(final int place) {
        final String words = Arrays.stream(NOT_IN_A_WORD.split(Values.text(at(place), "operation", "")))
                .filter(word -> !word.isEmpty()).map(word -> word.toUpperCase(Locale.ROOT))
                .collect(Collectors.joining("_"));
        final String name = words.isEmpty() || Character.isDigit(words.charAt(0)) ? "SIGN_IN" : words;
        return place == signIn ? name : name + "_" + place;
    }

    // The places of every request a test sends first, earliest first, for the fixture
    Set<Integer> places() {
        return used;
    }

    // The sign-in's place, if it came before the behaviour at that place and the behaviour's own request sends no
    // value the explore settings give
    List<Integer> of(final Map<?, ?> behaviour, final int at) {
        return signIn >= 0 && signIn < at && !textOf(behaviour).contains(GIVEN_TOKEN)
                ? Collections.singletonList(signIn) : Collections.emptyList();
    }

    Map<?, ?> at(final int place) {
        return (Map<?, ?>) behaviours.get(place);
    }

    private static int signInOf(final List<?> behaviours) {
        for (int at = 0; at < behaviours.size(); at++) {
            final Map<?, ?> each = (Map<?, ?>) behaviours.get(at);
            if ("POST".equals(RecordedRequest.methodOf(each)) && isTaken(each) && isSigningIn(each)) {
                return at;
            }
        }
        return -1;
    }

    // Sent a value the settings give, and set a cookie, as a sign-in sets the session's
    private static boolean isSigningIn(final Map<?, ?> behaviour) {
        return textOf(behaviour).contains(GIVEN_TOKEN) && Boolean.TRUE.equals(behaviour.get(SETS_COOKIE));
    }

    // Responded with a 2xx, or a redirect followed to one
    private static boolean isTaken(final Map<?, ?> behaviour) {
        final int status = Values.number(behaviour, "status", 0);
        return status >= FIRST_TAKEN && status < FIRST_REJECTED;
    }

    private static String textOf(final Map<?, ?> behaviour) {
        final Map<String, Object> request = RecordedRequest.of(behaviour);
        return request.get("address") + " " + request.get("body") + " " + request.get("headers");
    }
}
