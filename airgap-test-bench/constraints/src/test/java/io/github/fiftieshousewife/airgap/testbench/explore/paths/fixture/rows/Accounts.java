package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.persistence.Table;
import java.util.Optional;

public final class Accounts {

    private Accounts() {
    }

    public interface Repository<T, I> {

        Optional<T> findById(I id);
    }

    public interface AccountRepository extends Repository<Account, Long> {
    }

    @SuppressFBWarnings(value = {"NP_UNWRITTEN_FIELD", "UWF_UNWRITTEN_FIELD"},
            justification = "A fixture the walk reads, never runs")
    public static final class AccountRepositoryWrapper {

        private AccountRepository repository;

        public Account find(final long id) {
            return repository.findById(id).orElse(null);
        }
    }

    @Table(name = "M_ACCOUNT")
    public static final class Account {
    }
}
