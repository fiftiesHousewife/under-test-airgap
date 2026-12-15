package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Table;

// An entity whose check reads a flag through its getter, the flag kept as Y or N by a converter
@Table(name = "bookings")
public class Booking {

    @Column(name = "active_flag")
    @Convert(converter = YesNo.class)
    private boolean active;

    public boolean isActive() {
        return active;
    }
}
