package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import java.util.Optional;
import lombok.Builder;
import lombok.Value;

/**
 * Two sources that state a different rule for one field and keyword: the database schema, the Java classes, the SQL
 * or the code's comparisons, and the API document. The stricter rule refuses some value the looser one takes, such as
 * a column of 50 characters behind a field the document allows 100 for, or a field the code requires and the document
 * holds optional. That value, where one can be written, is what a schema deficiency test sends: the application should
 * respond with a 4xx, not a server error. A {@code required} rule the looser source doesn't hold is shown as its
 * {@code required} rule holding {@code false}. Its resolution is settled by the create's first success.
 */
@Value
@Builder(toBuilder = true)
public class Conflict {

    Rule stricter;
    Rule looser;
    String onlyLooserTakes;
    @Builder.Default
    Resolution resolution = Resolution.OPEN;

    /** @return the field both rules are on */
    public FieldPath getPath() {
        return stricter.getFieldPath();
    }

    /** @return the keyword of both rules' kind */
    public String getKeyword() {
        return stricter.getKeyword();
    }

    /** @return a value the looser rule takes and the stricter refuses, if one can be written */
    public Optional<String> valueOnlyTheLooserTakes() {
        return Optional.ofNullable(onlyLooserTakes);
    }
}
