package io.github.fiftieshousewife.airgap.localstart.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The tests of the server errors the application caused: a request the explorer sent that met an exception the
 * application threw, not one the stand-ins or rows the explorer made with SQL caused, is sent again expecting a 4xx,
 * and marked expected to fail with the exception and its cause. Each is in a class of its own beside its subject's,
 * such as {@code PlaceAnOrderServerErrorTest} (see the decision record on a server error whose cause is the
 * application). {@link #EXPECTED_TO_FAIL} is the key of why a test is expected to fail, {@link #CLIENT_ERROR} the key
 * marking a test that expects a 4xx, and {@link #SUFFIX} the end of a server error test class's name.
 */
public final class ServerErrorTests {

    public static final String EXPECTED_TO_FAIL = "expected_to_fail";
    public static final String CLIENT_ERROR = "client_error";
    public static final String SUFFIX = "ServerError";

    private static final List<String> STAND_INS = Arrays.asList("(a statement H2 rejected)",
            "(a value the explorer sent reached the SQL's text", "(a constraint the values sent break)",
            "where the explorer made rows with SQL");

    private ServerErrorTests() {
    }

    /**
     * @param behaviour a behaviour the explorer kept
     * @param subject what its tests are grouped under
     * @return the class its test goes under: the subject for a success, the subject's server error class for a
     *     server error the application caused; empty for any other
     */
    public static Optional<String> classOf(final Map<?, ?> behaviour, final String subject) {
        if (Outcomes.isSuccess(behaviour)) {
            return Optional.of(subject);
        }
        return isApplications(behaviour) ? Optional.of(subject + SUFFIX) : Optional.empty();
    }

    /**
     * Marks each test in a server error class as expecting a 4xx, and expected to fail with why.
     *
     * @param grouped the tests, by the class they go in
     * @return the same tests
     */
    public static Map<String, List<Map<?, ?>>> markAll(final Map<String, List<Map<?, ?>>> grouped) {
        grouped.entrySet().stream().filter(each -> each.getKey().endsWith(SUFFIX))
                .forEach(each -> each.getValue().forEach(ServerErrorTests::marked));
        return grouped;
    }

    @SuppressWarnings("unchecked")
    private static void marked(final Map<?, ?> behaviour) {
        final Map<Object, Object> test = (Map<Object, Object>) behaviour;
        test.put(CLIENT_ERROR, true);
        test.put(EXPECTED_TO_FAIL, String.format(Locale.ROOT, "the application responds with a server error, %s,"
                + " where it should respond with a 4xx", Values.text(test, "reason", "")));
    }

    // A server error whose exception the agent kept, and whose cause isn't a stand-in's
    private static boolean isApplications(final Map<?, ?> behaviour) {
        final String reason = Values.text(behaviour, "reason", "");
        return Values.number(behaviour, "status", 0) / 100 == 5 && !reason.isEmpty()
                && STAND_INS.stream().noneMatch(reason::contains);
    }
}
