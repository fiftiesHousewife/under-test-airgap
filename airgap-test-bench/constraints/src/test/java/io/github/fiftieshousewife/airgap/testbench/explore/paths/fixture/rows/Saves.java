package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

public class Saves {

    private final BranchRepository branches;
    private final OfficeRepository offices;

    public Saves(final BranchRepository branches, final OfficeRepository offices) {
        this.branches = branches;
        this.offices = offices;
    }

    public Object create(final String text) {
        final JsonObject body = JsonParser.parseString(text).getAsJsonObject();
        final Office office = offices.findById(body.get("officeId").getAsLong()).orElse(null);
        return branches.save(Branch.of(body.get("name").getAsString(), body.get("code").getAsString(), office));
    }

    public interface BranchRepository extends LendRows.Repository<Branch, Long> {
    }

    public interface OfficeRepository extends LendRows.Repository<Office, Long> {
    }

    @Table(name = "m_branch", uniqueConstraints = @UniqueConstraint(columnNames = {"office_id", "code"}))
    public static final class Branch {

        @Column(name = "name", nullable = false, unique = true, length = 100)
        private final String name;
        @Column(name = "code", length = 20)
        private final String code;
        @ManyToOne
        @JoinColumn(name = "office_id", nullable = false)
        private final Office office;
        @Column(name = "status")
        private final int status;

        private Branch(final String name, final String code, final Office office) {
            this.name = name;
            this.code = code;
            this.office = office;
            this.status = 100;
        }

        static Branch of(final String name, final String code, final Office office) {
            return new Branch(name.trim(), code, office);
        }
    }

    @Table(name = "m_office")
    public static final class Office {
    }
}
