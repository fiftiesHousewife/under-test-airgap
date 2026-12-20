package io.github.fiftieshousewife.airgap.testbench.explore.paths.values;

import java.util.Collections;
import java.util.Map;

/**
 * Runs a call only the application's code decides, such as an enum's lookup or a date's parse, on the application's
 * class path. The question is the call as a recipe: {@code call} with its {@code owner}, {@code descriptor},
 * {@code static}, {@code receiver} and {@code arguments}, each a recipe; {@code value} a JSON value; {@code date} a
 * date in ISO form; {@code field} a static field of {@code owner}; {@code new} an object made with no arguments. The
 * answer is {@code value}, {@code date}, {@code object} (the class of an object that can't be sent back) with its
 * {@code text}, or {@code threw} and the exception's class; empty when it can't be run. {@code NONE} runs nothing.
 */
public interface MethodRuns {

    MethodRuns NONE = ignored -> Collections.emptyMap();

    /**
     * @param recipe the call, as above
     * @return the answer, as above
     */
    Map<String, Object> run(Map<String, Object> recipe);
}
