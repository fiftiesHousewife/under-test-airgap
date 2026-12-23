package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

// The lending API's rows, each an entity whose table its annotation holds, and each table's repository, as an
// application written with a framework for its rows has them; TableRepositories serves each repository over H2
public final class LendingRows {

    private LendingRows() {
    }

    public interface Repository<T, I> {

        Optional<T> findById(I id);

        T save(T row);

        void deleteById(I id);
    }

    public interface OfficeRepository extends Repository<Office, Long> {
    }

    public interface ClientRepository extends Repository<Client, Long> {
    }

    public interface ProductRepository extends Repository<Product, Long> {
    }

    public interface LoanRepository extends Repository<Loan, Long> {
    }

    public interface ChargeRepository extends Repository<Charge, Long> {
    }

    // A row's columns as it is saved, its id left out
    public interface Row {
        Map<String, Object> columns();
    }

    @Table(name = "m_office")
    public record Office(Long id, String name) implements Row {

        @Override
        public Map<String, Object> columns() {
            return Map.of("name", name);
        }
    }

    @Table(name = "m_client")
    public record Client(Long id, long officeId, String name) implements Row {

        @Override
        public Map<String, Object> columns() {
            final Map<String, Object> columns = new LinkedHashMap<>();
            columns.put("office_id", officeId);
            columns.put("name", name);
            return columns;
        }
    }

    @Table(name = "m_product_loan")
    public record Product(Long id, String name, String shortName) implements Row {

        @Override
        public Map<String, Object> columns() {
            final Map<String, Object> columns = new LinkedHashMap<>();
            columns.put("name", name);
            columns.put("short_name", shortName);
            return columns;
        }
    }

    @Table(name = "m_loan")
    public record Loan(Long id, long clientId, long productId) implements Row {

        @Override
        public Map<String, Object> columns() {
            final Map<String, Object> columns = new LinkedHashMap<>();
            columns.put("client_id", clientId);
            columns.put("product_id", productId);
            return columns;
        }
    }

    @Table(name = "m_loan_charge")
    public record Charge(Long id, long loanId, BigDecimal amount) implements Row {

        @Override
        public Map<String, Object> columns() {
            final Map<String, Object> columns = new LinkedHashMap<>();
            columns.put("loan_id", loanId);
            columns.put("amount", amount);
            return columns;
        }
    }
}
