package io.github.fiftieshousewife.airgap.localstart.schemas.sources;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

// An entity's superclass with its key, as many applications have one, for JpaEntitiesTest.
@MappedSuperclass
@SuppressWarnings("unused")
class KeyedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
}
