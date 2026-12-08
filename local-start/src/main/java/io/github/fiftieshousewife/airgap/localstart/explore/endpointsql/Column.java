package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import lombok.Value;

// A column a placeholder reached, named table.column in lower case, the table empty when the statement doesn't say
// which of its tables holds it; how it was compared or written (=, like, in, value); and the statement's kind
@Value
class Column {

    String name;
    String how;
    String kind;

    boolean isWritten() {
        return "value".equals(how) || !"select".equals(kind);
    }

    String table() {
        return name.substring(0, name.lastIndexOf('.'));
    }
}
