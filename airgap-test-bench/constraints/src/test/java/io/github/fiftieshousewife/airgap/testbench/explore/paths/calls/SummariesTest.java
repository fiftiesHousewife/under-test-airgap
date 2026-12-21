package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Coded;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Commands;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Handler;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Mapped;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Parsing;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Reported;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Thrown;
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class SummariesTest {

    @Test
    @DisplayName("A callee's site is held in the caller's terms, behind the caller's own conditions")
    void liftsACalleesSiteIntoTheCaller() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Handler.class, "create", "(II)V"))
                .containsExactly("Handler$Validator.amount: new IllegalArgumentException amount.too.large"
                        + " if [(p1 * 2) > 1000, p2 > 0]");
    }

    @Test
    @DisplayName("A call on an interface reaches each implementation's sites")
    void reachesAnInterfacesImplementation() throws AnalyzerException {
        final String rule = Type.getDescriptor(Handler.Rule.class);
        assertThat(Analysed.pathsOf(Handler.class, "checked", String.format(Locale.ROOT, "(%sI)V", rule)))
                .containsExactly("Handler$Positive.check: new IllegalStateException not.positive if [p2 <= 0]");
    }

    @Test
    @DisplayName("Of a command bus's handlers, only the one whose annotation the request's constants match is read")
    void choosesTheHandlerTheRequestsConstantsMatch() throws AnalyzerException {
        final String bus = Type.getDescriptor(Commands.Bus.class);
        assertThat(Analysed.pathsOf(Commands.class, "createLoan", String.format(Locale.ROOT, "(%sI)V", bus)))
                .containsExactly("Commands$CreateLoan.handle: new IllegalArgumentException loan.amount"
                        + " if [p2 > 100]");
    }

    @Test
    @DisplayName("A value returned through four methods in turn is read as the request's field it comes from")
    void readsAValueReturnedThroughFourMethods() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Parsing.class, "named", "(Ljava/lang/String;)V"))
                .contains("Parsing.named: new IllegalArgumentException name.blank"
                        + " if [json(p1)[\"name\"].isEmpty() != 0]");
    }

    @Test
    @DisplayName("A call's value is what the method it runs returns")
    void readsACallsValueAsWhatItReturns() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Handler.class, "limited", "(I)V"))
                .containsExactly("Handler.limited: new IllegalArgumentException amount.above.limit if [p1 > 500]");
    }

    @Test
    @DisplayName("Each error added to a list the method throws for when it isn't empty is a site of its own")
    void readsEachCollectedErrorAsASite() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Collected.class, "validate", "(II)V")).contains(
                "Collected.validate: \"added to the error list\" amount.negative if [p1 < 0]",
                "Collected.validate: \"added to the error list\" term.too.long if [p2 > 360]");
    }

    @Test
    @DisplayName("Making an item of the list an exception is made with is a site, in whichever method throws it")
    void readsAReportedErrorAsASite() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Reported.class, "create", "(Ljava/lang/String;)V")).contains(
                "Reported$Builder.notBlank: \"error reported\" validation.name.blank if [p1 == null]");
    }

    @Test
    @DisplayName("A throw in a catch block holds that a call on the request's values in the try block threw")
    void readsACatchBlocksThrowAsTheTryBlocksCallThrowing() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Thrown.class, "parsed", "(Ljava/lang/String;)I")).contains(
                "Thrown.parsed: new IllegalStateException not a number"
                        + " if [Integer.parseInt(p1) throws \"RuntimeException\"]");
    }

    @Test
    @DisplayName("An exception's code is the one its constructor passes to its superclass's")
    void readsTheCodeAConstructorPassesOn() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Coded.class, "find", "(J)V")).containsExactly(
                "Coded.find: new Coded$LoanNotFound error.msg.loan.id.invalid if [p1 > 1000]");
    }

    @Test
    @DisplayName("An exception with no code takes the code its exception mapper holds")
    void readsTheMappersCode() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Mapped.class, "find", "(I)V"))
                .containsExactly("Mapped.find: new Mapped$NotFound error.msg.resource.not.found if [p1 < 0]");
    }

    @Test
    @DisplayName("Only a throw the application's mappers respond to with a 4xx is a site")
    void keepsOnlyThrowsMappedToAClientError() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Mapped.class, "check", "(I)V"))
                .containsExactly("Mapped.check: new Mapped$NotFound error.msg.resource.not.found if [p1 < 0]");
    }
}
