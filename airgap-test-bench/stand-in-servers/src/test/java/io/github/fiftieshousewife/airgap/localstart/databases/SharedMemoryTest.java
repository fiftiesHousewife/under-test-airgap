package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

// Before a Postgres server starts, the loop counts the shared memory segments held against the machine's limit, and
// says how to free one when none is left. A limit or a count it can't read stops nothing.
class SharedMemoryTest {

    @Test
    void countsTheSegmentsIpcsListsOnMacOsAndOnLinux() {
        assertAll(
                () -> assertThat(SharedMemory.segmentsIn(Arrays.asList("IPC status from <running system> as of now",
                        "T     ID     KEY        MODE       OWNER    GROUP", "Shared Memory:",
                        "m  65536 0x0052e2c1 --rw------- ann staff", "m  65537 0x0052e2c2 --rw------- ann staff", "")))
                        .isEqualTo(2),
                () -> assertThat(SharedMemory.segmentsIn(Arrays.asList("------ Shared Memory Segments --------",
                        "key        shmid      owner      perms      bytes      nattch     status",
                        "0x0052e2c1 3          ann        600        56         6", ""))).isEqualTo(1),
                () -> assertThat(SharedMemory.segmentsIn(Arrays.<String>asList())).isZero());
    }

    @Test
    void saysHowToFreeASegmentOnlyWhenEveryOneIsHeld() {
        assertAll(
                () -> assertThat(SharedMemory.whyNoneIsFree(32, 32)).contains(
                        "all 32 shared memory segments this machine allows are held", "ipcs -m -a", "ipcrm -m"),
                () -> assertThat(SharedMemory.whyNoneIsFree(32, 31)).isNull(),
                () -> assertThat(SharedMemory.whyNoneIsFree(0, 40)).as("a limit that can't be read").isNull(),
                () -> assertThat(SharedMemory.number("4096")).isEqualTo(4096),
                () -> assertThat(SharedMemory.number("sysctl: unknown oid")).isZero());
    }
}
