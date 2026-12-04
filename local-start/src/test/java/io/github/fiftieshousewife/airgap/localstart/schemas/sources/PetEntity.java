package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// Entities as an application maps them, for JpaEntitiesTest: names given and left out, a join, and fields that are no
// columns.
@Entity
@Table(name = "pets")
@SuppressWarnings("unused")
@SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Only the fields' annotations are read")
class PetEntity extends KeyedEntity {
    private static final int MOST = 3;
    @Column(name = "pet_name")
    private String name;
    private LocalDate birthDate;
    private BigDecimal weight;
    private int age;
    @ManyToOne
    @JoinColumn(name = "owner_ref")
    private OwnerEntity owner;
    @ManyToOne
    private OwnerEntity vet;
    @OneToMany
    private List<String> visits;
    @Transient
    private String shown;
    private transient String cached;

    @Entity
    @SuppressFBWarnings(value = "UUF_UNUSED_FIELD", justification = "Only the fields' annotations are read")
    static class OwnerEntity extends KeyedEntity {
        private String lastName;
    }
}
