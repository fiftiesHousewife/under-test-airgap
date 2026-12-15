package io.github.fiftieshousewife.airgap.dialectcontracts;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

// The corpora and approved files the build names, and where each run's files are written.
final class Contracts {

    private Contracts() {
    }

    static List<Corpus> corpora() {
        return Corpora.all(new File(System.getProperty("airgap.corpora", "corpora")));
    }

    // The corpora written for Postgres, which a real Postgres is recorded from
    static List<Corpus> onPostgres() {
        return corpora().stream().filter(corpus -> "postgresql".equals(corpus.getDialect()))
                .collect(Collectors.toList());
    }

    static Approved approved() {
        return new Approved(Path.of(System.getProperty("airgap.approved", "approved")),
                Path.of("build", "dialect-contracts"), Boolean.getBoolean("airgap.approve"));
    }
}
