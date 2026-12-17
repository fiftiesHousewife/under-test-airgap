package io.github.fiftieshousewife.airgap.testbench.explore.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassFiles;
import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ThrownTypesTest {

    @Test
    @DisplayName("A method that throws may throw each exception it creates, and none of the other types it creates")
    void readsEachExceptionAMethodThatThrowsCreates() throws IOException {
        assertThat(ThrownTypes.createdWhereThrown(FixtureMethods.classes(),
                FixtureMethods.method("BuiltValidator", "validate")))
                .containsExactly(FixtureMethods.FIXTURE + "TermsInvalid");
    }

    @Test
    @DisplayName("A type created beside a throw, its constructor taking a list, is no exception: it gathers no errors")
    void leavesOutATypeThatCannotBeThrown() throws IOException {
        assertThat(ThrownTypes.createdWhereThrown(FixtureMethods.classes(),
                FixtureMethods.method("ScheduledValidator", "check")))
                .containsExactly(FixtureMethods.FIXTURE + "TermsInvalid");
    }

    @Test
    @DisplayName("A method that holds no throw throws no type it creates")
    void readsNoneInAMethodThatDoesNotThrow() throws IOException {
        assertThat(ThrownTypes.createdWhereThrown(FixtureMethods.classes(),
                FixtureMethods.method("TermErrors", "parameter"))).isEmpty();
    }

    @Test
    @DisplayName("A type is judged through the application's own classes, and by name once its superclasses leave them")
    void followsSuperclassesThroughTheApplicationsClasses() {
        final ClassFiles classes = FixtureMethods.classes();
        assertAll(
                () -> assertThat(ThrownTypes.isThrowable(classes, FixtureMethods.FIXTURE + "RateInvalid")).isTrue(),
                () -> assertThat(ThrownTypes.isThrowable(classes, FixtureMethods.FIXTURE + "TermSchedule")).isFalse(),
                () -> assertThat(ThrownTypes.isThrowable(classes, "javax/naming/NamingException")).isTrue(),
                () -> assertThat(ThrownTypes.isThrowable(classes, "a/b/Missing")).isFalse());
    }
}
