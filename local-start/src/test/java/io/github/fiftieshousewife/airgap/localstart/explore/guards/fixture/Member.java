package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import jakarta.persistence.Column;
import jakarta.persistence.Table;

// An entity whose check reads its status through its status enum
@Table(name = "m_member")
public class Member {

    @Column(name = "status_enum")
    private Integer status;

    @Column(name = "display_name")
    private String name;

    private Member parent;

    public boolean isNotActive() {
        return !isActive();
    }

    public boolean isActive() {
        return MemberStatus.fromInt(status).isActive();
    }

    public boolean isChild() {
        return parent != null;
    }

    public String getName() {
        return name;
    }
}
