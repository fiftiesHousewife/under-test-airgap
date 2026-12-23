package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public final class LendRows {

    private static final int ACTIVE = 300;

    private LendRows() {
    }

    public interface Repository<T, I> {

        Optional<T> findById(I id);

        T save(T row);

        T saveAndFlush(T row);
    }

    public interface ProductRepository extends Repository<Product, Long> {

        Optional<Product> findByExternalId(String externalId);

        boolean existsByName(String name);

        Optional<Product> findByIdAndName(Long id, String name);
    }

    public interface ClientRepository extends Repository<Client, Long> {
    }

    public interface GroupRepository extends Repository<Group, Long> {
    }

    public interface CalendarRepository extends Repository<Calendar, Long> {
    }

    public interface LinkRepository extends Repository<Link, Long> {
    }

    public interface HolidayRepository extends Repository<Holiday, Long> {

        Optional<Holiday> findByDay(LocalDate day);

        List<Holiday> findByOffice(long officeId);
    }

    public static final class ClientWrapper {

        private ClientRepository repository;

        @SuppressFBWarnings(value = "NP_UNWRITTEN_FIELD", justification = "A fixture the walk reads, never runs")
        public Client findOne(final long id) {
            return repository.findById(id).orElseThrow(() -> new IllegalArgumentException("client.not.found"));
        }
    }

    @SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "A fixture the walk reads, never runs")
    public static final class Repositories {

        GroupRepository groups;
        HolidayRepository holidays;
        CalendarRepository calendars;
        LinkRepository links;
    }

    @Table(name = "M_PRODUCT")
    @SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "A fixture the walk reads, never runs")
    public static final class Product {

        private boolean allowsTranche;
        private Terms terms;

        public boolean isAllowsTranche() {
            return allowsTranche;
        }

        public Terms getTerms() {
            return terms;
        }
    }

    @SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "A fixture the walk reads, never runs")
    public static final class Terms {

        private int count;

        public int getCount() {
            return count;
        }
    }

    @Table(name = "M_CLIENT")
    @SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "A fixture the walk reads, never runs")
    public static final class Client {

        @Column(name = "status_enum")
        private int status;

        private Long closedBy;
        private boolean vip;
        private long officeId;

        public boolean isVip() {
            return vip;
        }

        public boolean isNotActive() {
            return status != ACTIVE;
        }

        public Long getClosedBy() {
            return closedBy;
        }

        public long getOfficeId() {
            return officeId;
        }
    }

    @Table(name = "M_GROUP")
    public static final class Group {
    }

    @Table(name = "M_CALENDAR")
    public static final class Calendar {
    }

    @Table(name = "M_LINK")
    public static final class Link {
    }

    @Table(name = "M_HOLIDAY")
    @SuppressFBWarnings(value = "UWF_UNWRITTEN_FIELD", justification = "A fixture the walk reads, never runs")
    public static final class Holiday {

        private LocalDate day;

        public boolean isOn(final LocalDate other) {
            return other.equals(day);
        }
    }
}
