package io.github.fiftieshousewife.airgap.localstart.databases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// A dead Postgres server's segment is one this user owns, with nothing attached and a key Postgres makes, its port
// times 1000 plus a small number, read from ipcs's listing on macOS and on Linux; a running server's, another
// user's and another program's are kept
class LeftSegmentsTest {

    private static final List<String> MAC = Arrays.asList(
            "IPC status from <running system> as of Tue Dec 15 19:30:58 GMT 2026",
            "T     ID     KEY        MODE       OWNER    GROUP  CREATOR   CGROUP NATTCH  SEGSZ  CPID  LPID   ATIME"
                    + "    DTIME    CTIME",
            "Shared Memory:",
            "m  65536 0x003ac7a9 --rw------- tester staff tester staff 0 56 812 812 19:01:02 19:05:00 19:01:02",
            "m  65537 0x003ac7aa --rw------- tester staff tester staff 1 56 813 813 19:01:02 no-entry 19:01:02",
            "m  65538 0x003ac7ab --rw------- other staff other staff 0 56 814 814 19:01:02 19:05:00 19:01:02",
            "m  65539 0x51001234 --rw------- tester staff tester staff 0 56 815 815 19:01:02 19:05:00 19:01:02");

    private static final List<String> LINUX = Arrays.asList(
            "",
            "------ Shared Memory Segments --------",
            "key        shmid      owner      perms      bytes      nattch     status",
            "0x003ac7a9 32768      tester     600        56         0",
            "0x003ac7aa 32769      tester     600        56         2          dest",
            "0x00000000 32770      tester     600        56         0");

    @Test
    void takesOnlyTheSegmentsOfDeadPostgresServersOfThisUser() {
        assertAll(() -> assertThat(LeftSegments.deadServers(MAC, "tester")).containsExactly("65536"),
                () -> assertThat(LeftSegments.deadServers(LINUX, "tester")).containsExactly("32768"),
                () -> assertThat(LeftSegments.deadServers(Arrays.asList("ipcs: not permitted"), "tester")).isEmpty());
    }
}
