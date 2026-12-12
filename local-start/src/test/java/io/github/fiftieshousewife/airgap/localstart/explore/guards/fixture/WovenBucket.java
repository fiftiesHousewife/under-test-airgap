package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

// An entity whose getter reads its field through another method, as a JPA provider that rewrites entities at build
// time leaves it
@Table(name = "m_woven_bucket")
public class WovenBucket {

    @Column(name = "bucket_type")
    @Enumerated(EnumType.STRING)
    private BucketType type;

    public BucketType getType() {
        return persistedType();
    }

    private BucketType persistedType() {
        return type;
    }
}
