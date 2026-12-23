package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import com.google.gson.JsonObject;

// A response of the lending API: a row the body names not there a 404, any other check the body fails a 400, and any
// other exception a 500, as a framework maps them, each failure's body its code
record Answer(int status, String body) {

    static Answer of(final RuntimeException failed) {
        return failed(status(failed), failed.getMessage());
    }

    static Answer failed(final int status, final String code) {
        final JsonObject failure = new JsonObject();
        failure.addProperty("code", code);
        return new Answer(status, failure.toString());
    }

    private static int status(final RuntimeException failed) {
        if (failed instanceof NotFound) {
            return 404;
        }
        return failed instanceof IllegalArgumentException || failed instanceof IllegalStateException ? 400 : 500;
    }
}
