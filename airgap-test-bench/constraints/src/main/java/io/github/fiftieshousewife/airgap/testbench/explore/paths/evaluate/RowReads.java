package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds.RowRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.util.Optional;

// A read of one row by id (see RowRead), from the rows the chain made. One that returns an Optional holds the row in
// one
final class RowReads {

    private RowReads() {
    }

    // The row read, held in an Optional where the call returns one
    static Value read(final CallOf call, final Value id, final ChainRows rows) {
        final Value row = id.then(each -> rows.find(RowRead.kindOf(call).orElse(""), each));
        return call.getDescriptor().endsWith(")Ljava/util/Optional;")
                ? row.then(found -> Value.of(Optional.ofNullable(found))) : row;
    }

    static Value member(final Object row, final String name) {
        return row instanceof Row ? ((Row) row).member(name) : Value.undecided();
    }
}
