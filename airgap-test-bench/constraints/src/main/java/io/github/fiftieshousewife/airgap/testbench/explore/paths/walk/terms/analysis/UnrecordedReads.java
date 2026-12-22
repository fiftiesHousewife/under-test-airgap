package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.objectweb.asm.Type;

// The JDK's reads of the application's JVM that its record of settings holds no value for: environment variables,
// system properties read as numbers or truth values, and what changes as the application runs, the clock and random
// values. Each, by its class and method, is unknown to a judge in another JVM
final class UnrecordedReads {

    static final List<String> ALL = Collections.unmodifiableList(Arrays.asList(call(System.class, "getenv"),
            call(Boolean.class, "getBoolean"), call(Integer.class, "getInteger"), call(Long.class, "getLong"),
            call(System.class, "currentTimeMillis"), call(System.class, "nanoTime"), call(Math.class, "random"),
            call(UUID.class, "randomUUID"), call(ThreadLocalRandom.class, "current"), call(Clock.class, "systemUTC"),
            call(Clock.class, "systemDefaultZone"), call(Instant.class, "now"), call(LocalDate.class, "now"),
            call(LocalDateTime.class, "now"), call(LocalTime.class, "now"), call(ZonedDateTime.class, "now"),
            call(OffsetDateTime.class, "now"), call(Year.class, "now"), call(YearMonth.class, "now")));

    private UnrecordedReads() {
    }

    // A call by its class's internal name and its method's name, as a term's owner and name join
    static String call(final Class<?> owner, final String name) {
        return Type.getInternalName(owner) + "." + name;
    }
}
