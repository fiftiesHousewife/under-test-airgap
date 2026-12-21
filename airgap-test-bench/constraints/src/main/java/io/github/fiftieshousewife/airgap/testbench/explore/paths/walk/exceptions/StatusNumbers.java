package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions;

import java.util.HashMap;
import java.util.Map;

/** The HTTP status an exception mapper gives, as a number, from the number or the name of JAX-RS's status it uses. */
public final class StatusNumbers {

    public static final int BAD_REQUEST = 400;
    public static final int SERVER_ERROR = 500;

    private static final Map<String, Integer> BY_NAME = new HashMap<>();

    static {
        BY_NAME.put("BAD_REQUEST", BAD_REQUEST);
        BY_NAME.put("UNAUTHORIZED", 401);
        BY_NAME.put("FORBIDDEN", 403);
        BY_NAME.put("NOT_FOUND", 404);
        BY_NAME.put("METHOD_NOT_ALLOWED", 405);
        BY_NAME.put("NOT_ACCEPTABLE", 406);
        BY_NAME.put("CONFLICT", 409);
        BY_NAME.put("PRECONDITION_FAILED", 412);
        BY_NAME.put("UNPROCESSABLE_ENTITY", 422);
    }

    private StatusNumbers() {
    }

    /**
     * @param status a status as a mapper gives it: a number, or the name of a JAX-RS status
     * @return its number; a server error for a name of any other status
     */
    public static int of(final String status) {
        return Character.isDigit(status.charAt(0)) ? Integer.parseInt(status) : BY_NAME.getOrDefault(status,
                SERVER_ERROR);
    }
}
