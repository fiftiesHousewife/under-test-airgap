package io.github.fiftieshousewife.airgap.dialects.calls;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;

/**
 * One answer a stubbed call gives, in the order the caller reads them: rows, each column with its name and H2 type,
 * or an error, the database's own code and message.
 */
@Getter
public final class Answer {

    private final List<String[]> columns = new ArrayList<>();
    private final List<List<String>> rows = new ArrayList<>();
    private final int errorCode;
    private final String errorMessage;

    private Answer(final int errorCode, final String errorMessage) {
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    static Answer rows(final List<String[]> columns) {
        final Answer answer = new Answer(0, null);
        answer.columns.addAll(columns);
        return answer;
    }

    static Answer error(final int code, final String message) {
        return new Answer(code, message);
    }

    /** @return whether it is an error, not rows */
    public boolean isError() {
        return errorMessage != null;
    }

    void addRow(final List<String> row) {
        rows.add(row);
    }
}
