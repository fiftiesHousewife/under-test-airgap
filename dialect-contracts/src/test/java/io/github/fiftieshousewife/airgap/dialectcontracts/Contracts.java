package io.github.fiftieshousewife.airgap.dialectcontracts;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

// The corpora and approved files the build names, and where each run's files are written.
final class Contracts {

    private Contracts() {
    }

    static List<Corpus> corpora() {
        return Corpora.all(new File(System.getProperty("airgap.corpora", "corpora")));
    }

    static Approved approved() {
        return new Approved(Paths.get(System.getProperty("airgap.approved", "approved")),
                Path.of("build", "dialect-contracts"), Boolean.getBoolean("airgap.approve"));
    }
}
