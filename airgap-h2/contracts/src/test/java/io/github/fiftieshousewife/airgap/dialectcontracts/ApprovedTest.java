package io.github.fiftieshousewife.airgap.dialectcontracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A run's lines are held against the approved file: none approved fails, saying how to approve; approving writes
// it; the same lines pass; other lines fail, naming the lines each side has.
class ApprovedTest {

    @Test
    void holdsARunToWhatWasApproved(@TempDir final Path folder) throws IOException {
        final Approved checking = new Approved(folder.resolve("approved"), folder.resolve("made"), false);
        final Approved approving = new Approved(folder.resolve("approved"), folder.resolve("made"), true);
        final String unapproved = checking.check("c/ledger.txt", Arrays.asList("a", "b"));
        final String approval = approving.check("c/ledger.txt", Arrays.asList("a", "b"));
        assertAll(
                () -> assertThat(unapproved).contains("nothing approved", "-PapproveDialectContracts"),
                () -> assertThat(approval).isNull(),
                () -> assertThat(checking.check("c/ledger.txt", Arrays.asList("a", "b"))).isNull(),
                () -> assertThat(checking.check("c/ledger.txt", Arrays.asList("a", "c")))
                        .contains("approved only: b", "now only: c"),
                () -> assertThat(checking.check("c/ledger.txt", Arrays.asList("b", "a"))).contains("another order"));
    }
}
