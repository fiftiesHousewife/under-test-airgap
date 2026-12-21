package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Categories.Category;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * The rule an error site checks, read from every path to it: where it is, the code it reports and the arguments it
 * reports it with, which hold its message where the code is computed; the status the request ends with, its kind,
 * the body fields it checks; its triggers, the ways the check is reached as alternatives, each the conditions on
 * other body fields one path holds before it, which hold together; its cases, each the site's own check as text; and
 * how it is decided, with the call to run or why it is undecided.
 */
@Value
@Builder
public class Rule {
    String site;
    String code;
    List<String> arguments;
    int status;
    Category kind;
    List<String> fields;
    List<List<String>> triggers;
    List<String> cases;
    Decided decided;
    String why;
}
