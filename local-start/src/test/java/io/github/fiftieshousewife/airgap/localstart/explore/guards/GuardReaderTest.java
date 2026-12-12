package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GuardReaderTest {

    private static final String FIXTURE = "io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture.";

    private static Optional<byte[]> classFile(final String path) {
        try (InputStream in = GuardReaderTest.class.getClassLoader().getResourceAsStream(path)) {
            return in == null ? Optional.empty() : Optional.of(readAll(in));
        } catch (IOException unreadable) {
            return Optional.empty();
        }
    }

    private static byte[] readAll(final InputStream in) throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final byte[] buffer = new byte[8192];
        for (int read = in.read(buffer); read > 0; read = in.read(buffer)) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private static Optional<Guard> guardOf(final String frame) {
        return new GuardReader(GuardReaderTest::classFile).of(ThrownAt.of(frame), FIXTURE + "MemberNotActiveException");
    }

    @Test
    void readsTheCheckBeforeAThrowBackToTheColumnItReadsAndTheValuesItComparesWith() {
        final Guard guard = guardOf(FIXTURE + "MemberValidator.lambda$validate$0:15").orElseThrow(AssertionError::new);

        assertAll(
                () -> assertThat(guard.getEntity()).isEqualTo(FIXTURE + "Member"),
                () -> assertThat(guard.getTable()).isEqualTo("m_member"),
                () -> assertThat(guard.getMethod()).isEqualTo("isNotActive"),
                () -> assertThat(guard.isPasses()).isFalse(),
                () -> assertThat(guard.getColumns()).containsOnly(entry("status",
                        "status_enum")),
                () -> assertThat(guard.getCandidates()).contains(100, 300, 600));
    }

    @Test
    void readsTheEnclosingCheckThatReadsAColumnWhenChecksAreNested() {
        final Guard guard = guardOf(FIXTURE + "MemberValidator.validateChild:25").orElseThrow(AssertionError::new);

        assertAll(
                () -> assertThat(guard.getMethod()).isEqualTo("isNotActive"),
                () -> assertThat(guard.getColumns()).containsOnly(entry("status", "status_enum")));
    }

    @Test
    void readsThatTrueAPassesACheckWhoseFalseResultMakesTheException() {
        assertThat(guardOf(FIXTURE + "MemberValidator.validateActive:30")).hasValueSatisfying(guard -> assertAll(
                () -> assertThat(guard.getMethod()).isEqualTo("isActive"),
                () -> assertThat(guard.isPasses()).isTrue()));
    }

    @Test
    void readsNothingWhenTheTestBeforeTheThrowIsNotOnACallReturningTrueOrFalse() {
        assertThat(guardOf(FIXTURE + "MemberValidator.validateNamed:36")).isEmpty();
    }

    @Test
    void readsNothingWhenTheMethodMakesNoExceptionOfThatClass() {
        assertThat(guardOf(FIXTURE + "MemberValidator.validateOtherwise:42")).isEmpty();
    }

    @Test
    void readsNothingWhenTheClassHasNoMethodOfThatName() {
        assertThat(guardOf(FIXTURE + "MemberValidator.missing:1")).isEmpty();
    }

    @Test
    void readsNothingWhenTheFrameIsNotOnTheClassPath() {
        assertThat(guardOf("com.example.Missing.check:3")).isEmpty();
    }

    @Test
    void readsTheCheckThatKeepsAFailuresCodeFromBeingRecordedInAnotherMethodOfTheClassThatThrew() {
        final Optional<Guard> guard = new GuardReader(GuardReaderTest::classFile)
                .ofCode(ThrownAt.of(FIXTURE + "MemberRecords.throwIfFailed:25"), "not.an.active.member");

        assertThat(guard).hasValueSatisfying(each -> assertAll(
                () -> assertThat(each.getMethod()).isEqualTo("isNotActive"),
                () -> assertThat(each.isPasses()).isFalse(),
                () -> assertThat(each.getColumns()).containsOnly(entry("status", "status_enum"))));
    }

    @Test
    void readsNoCheckForACodeNoMethodOfTheClassThatThrewLoads() {
        assertThat(new GuardReader(GuardReaderTest::classFile)
                .ofCode(ThrownAt.of(FIXTURE + "MemberRecords.throwIfFailed:25"), "not.a.known.code")).isEmpty();
    }

    @Test
    void readsACheckThatComparesAColumnWithAConstantKeptByName() {
        assertThat(guardOf(FIXTURE + "BucketValidator.validateWorking:11")).hasValueSatisfying(guard -> assertAll(
                () -> assertThat(guard.getTable()).isEqualTo("m_bucket"),
                () -> assertThat(guard.getColumns()).containsOnly(entry("type", "bucket_type")),
                () -> assertThat(guard.getPassing()).isEqualTo("WORKING")));
    }

    @Test
    void readsACheckThatComparesAColumnWithAConstantKeptByPosition() {
        assertThat(guardOf(FIXTURE + "BucketValidator.validateRank:17")).hasValueSatisfying(guard -> assertAll(
                () -> assertThat(guard.getColumns()).containsOnly(entry("rank", "rank_enum")),
                () -> assertThat(guard.getPassing()).isEqualTo("1")));
    }

    @Test
    void readsNoValueForACheckThatAColumnDifferFromAConstant() {
        assertThat(guardOf(FIXTURE + "BucketValidator.validateNotLoan:23").map(Guard::getPassing)).isEmpty();
    }

    @Test
    void readsAComparisonAfterACheckThatTheEntityWasFound() {
        assertThat(guardOf(FIXTURE + "BucketValidator.validateFound:29").map(Guard::getPassing)).hasValue("WORKING");
    }

    @Test
    void readsTheColumnAGetterReadsThroughAnotherMethodOfItsEntity() {
        assertThat(guardOf(FIXTURE + "BucketValidator.validateWoven:36")).hasValueSatisfying(guard -> assertAll(
                () -> assertThat(guard.getColumns()).containsOnly(entry("type", "bucket_type")),
                () -> assertThat(guard.getPassing()).isEqualTo("WORKING")));
    }
}
