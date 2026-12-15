package io.github.fiftieshousewife.airgap.testbench.behaviourtests.naming;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The tests of the server errors the application caused: a request the explorer sent that met an exception the
 * application threw, not one the stand-ins or rows the explorer made with SQL caused, is sent again expecting a 4xx,
 * or a 2xx where the cause is a calculation on rows the application reached, as the request was one it should take,
 * and marked expected to fail with the exception and its cause. Each is in a class of its own beside its subject's,
 * such as {@code PlaceAnOrderServerErrorTest} (see the decision record on a server error whose cause is the
 * application). {@link #EXPECTED_TO_FAIL} is the key of why a test is expected to fail, {@link #EXPECTED_STATUS} the
 * key of the range of statuses a server error's test expects, 4xx or 2xx, and {@link #SUFFIX} the end of a server
 * error test class's name.
 */
public final class ServerErrorTests {

    public static final String EXPECTED_TO_FAIL = "expected_to_fail";
    public static final String EXPECTED_STATUS = "expected_status";
    public static final String SUFFIX = "ServerError";

    private static final String SHOULD_SUCCEED = "where it should respond with a 2xx)";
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
     * Marks each test in a server error class as expecting a 4xx, or a 2xx for a calculation that divided by zero,
     * and expected to fail with why.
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
        final String reason = Values.text(test, "reason", "");
        final String expected = expectsSuccess(test) ? "2xx" : "4xx";
        test.put(EXPECTED_STATUS, expected);
        test.put(EXPECTED_TO_FAIL, String.format(Locale.ROOT, "the application responds with a server error, %s,"
                + " where it should respond with a %s", reason, expected));
    }

    // Whether a server error's request was one the application should take, its cause a calculation on its rows
    static boolean expectsSuccess(final Map<?, ?> behaviour) {
        return Values.text(behaviour, "reason", "").contains(SHOULD_SUCCEED);
    }

    // A server error whose exception the agent kept, and whose cause isn't a stand-in's
    private static boolean isApplications(final Map<?, ?> behaviour) {
        final String reason = Values.text(behaviour, "reason", "");
        return Values.number(behaviour, "status", 0) / 100 == 5 && !reason.isEmpty()
                && STAND_INS.stream().noneMatch(reason::contains);
    }
}
