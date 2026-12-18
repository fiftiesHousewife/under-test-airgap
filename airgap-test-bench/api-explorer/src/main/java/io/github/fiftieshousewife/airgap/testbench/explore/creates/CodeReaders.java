package io.github.fiftieshousewife.airgap.testbench.explore.creates;

import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.ComparedFirst;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.ComparisonRecords;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.EnteredRecords;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.faults.FaultChecks;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.faults.FaultCodeValues;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.faults.FaultNullKeys;
import io.github.fiftieshousewife.airgap.testbench.explore.declared.BodyConstraints;
import io.github.fiftieshousewife.airgap.testbench.explore.entities.SavedTables;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.plan.FrameRules;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.function.Supplier;

// What each create's tries read from the application's classes: the keys a fault read as NULL, the checks its
// validators make, the values its code compares a field with, the tables the methods a try entered save a row in, and
// the limits a body's classes declare. Each reads the methods a try entered from the record's folder
final class CodeReaders {

    private final List<File> classPath;
    private final File record;
    private final ServerFaults faults;

    CodeReaders(final List<File> classPath, final File record, final ServerFaults faults) {
        this.classPath = classPath;
        this.record = record;
        this.faults = faults;
    }

    OperationCreates.OperationCreatesBuilder into(final OperationCreates.OperationCreatesBuilder creates)
            throws IOException {
        final ClassPathFiles files = new ClassPathFiles(classPath);
        final ClassFiles classes = new ClassFiles(files);
        final Supplier<List<String>> entered = new EnteredRecords(record.getParentFile()).ofEach(faults::lastId);
        final SavedTables saved = new SavedTables(classes);
        return creates.nullKeys(new FaultNullKeys(classPath))
                .codeChecks(new FaultChecks(classPath))
                .codeValues(FrameRules.after(
                        new ComparedFirst(FaultCodeValues.of(classPath, record), faults,
                                new ComparisonRecords(record.getParentFile())),
                        new FrameRules(classes, entered)))
                .savedByLast(() -> saved.of(entered.get()))
                .declared(new BodyConstraints(files));
    }
}
