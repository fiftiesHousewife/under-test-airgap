package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

// An entity whose type a check compares with a constant, kept by name, and whose rank by position
@Table(name = "m_bucket")
public class Bucket {

    @Column(name = "bucket_type")
    @Enumerated(EnumType.STRING)
    private BucketType type;

    @Column(name = "rank_enum")
    private BucketType rank;

    @Column(name = "account_type")
    private Integer accountType;

    public BucketType getType() {
        return type;
    }

    public BucketType getRank() {
        return rank;
    }

    public Integer getAccountType() {
        return accountType;
    }
}
