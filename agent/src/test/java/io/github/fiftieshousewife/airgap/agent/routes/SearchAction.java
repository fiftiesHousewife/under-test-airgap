package io.github.fiftieshousewife.airgap.agent.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.apache.struts.action.Action;

/** A plain Struts 1 action, whose execute the framework's own class supplies. */
@SuppressFBWarnings(value = "STRUTS1_ENDPOINT", justification = "A test action no request ever reaches")
public class SearchAction extends Action {
}
