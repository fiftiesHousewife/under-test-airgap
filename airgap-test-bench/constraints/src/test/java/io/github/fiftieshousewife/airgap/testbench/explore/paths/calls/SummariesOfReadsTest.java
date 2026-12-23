package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Entity;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.JsonBody;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Kinds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Parsing;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Lambdas;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Supported;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class SummariesOfReadsTest {

    @Test
    @DisplayName("A request's JSON is read member by member, and a read of the wrong kind of value is a site")
    void readsTheRequestsJson() throws AnalyzerException {
        assertThat(Analysed.pathsOf(JsonBody.class, "create", "(Lcom/google/gson/JsonObject;)V")).containsExactly(
                "JsonBody.create: new IllegalArgumentException name.required if [p1 has \"name\" == 0]",
                "JsonBody.city: new IllegalArgumentException city.blank"
                        + " if [p1[\"address\"][\"city\"].isEmpty() != 0]",
                "JsonBody.lines: new IllegalArgumentException line.amount"
                        + " if [p1[\"lines\"][][\"amount\"] > 100, p1[\"lines\"][].hasNext() != 0]",
                "JsonBody.lines: \"wrong type\" type.object"
                        + " if [p1[\"lines\"][].hasNext() != 0, p1[\"lines\"][] is not \"object\"]",
                "JsonBody.lines: \"wrong type\" type.number if [p1[\"lines\"][].hasNext() != 0,"
                        + " p1[\"lines\"][][\"amount\"] is not \"number\"]");
    }

    @Test
    @DisplayName("JSON parsed from the request's text is the root every read of it starts from")
    void readsFromTheParsedText() throws AnalyzerException {
        assertThat(Analysed.pathsOf(JsonBody.class, "submit", "(Ljava/lang/String;)V")).contains(
                "JsonBody.create: new IllegalArgumentException name.required if [json(p1) has \"name\" == 0]");
    }

    @Test
    @DisplayName("A field the method stored earlier reads as the value stored")
    void readsAStoredFieldAsItsValue() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Entity.class, "<init>", "(I)V"))
                .containsExactly("Entity.<init>: new IllegalArgumentException term.too.long if [p1 > 360]");
    }

    @Test
    @DisplayName("The accessors JPA weaving adds read and write the entity's fields")
    void readsWovenAccessorsAsFields() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Entity.class, "woven", "(I)V"))
                .containsExactly("Entity.woven: new IllegalArgumentException term.too.short if [p1 < 1]");
    }

    @Test
    @DisplayName("A lambda given to orElseThrow runs when the optional is empty, with what it captured")
    void runsALambdaGivenToOrElseThrow() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Lambdas.class, "found", "(Ljava/util/Optional;I)I")).containsExactly(
                "Lambdas.lambda$found$0: new IllegalStateException office.not.found.* if [p1.isEmpty() == 1]");
    }

    @Test
    @DisplayName("A lambda called where it is made runs with what it captured and the call's arguments")
    void runsALambdaWhereItIsCalled() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Lambdas.class, "each", "(II)V")).containsExactly(
                "Lambdas.lambda$each$0: new IllegalArgumentException amount.over.limit if [p2 > p1]");
    }

    @Test
    @DisplayName("A field of an enum's constant reads as the value its constructor stored")
    void readsAnEnumConstantsField() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Kinds.class, "checked", "(I)V"))
                .containsExactly("Kinds.checked: new IllegalArgumentException joint.not.supported if [p1 == 3]");
    }

    @Test
    @DisplayName("Each key of the body is checked against the constant set of names a static initialiser made")
    void readsTheSupportedNames() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Supported.class, "create", "(Ljava/lang/String;)V")).containsExactly(
                "Supported.create: new IllegalArgumentException parameter.unsupported"
                        + " if [[name, amount].contains(each key of json(p1)) == 0,"
                        + " each key of json(p1).hasNext() != 0]",
                "Supported.create: \"wrong type\" type.object if [json(p1) is not \"object\"]");
    }

    @Test
    @DisplayName("A lambda passed to a helper runs where the helper calls it, under the helper's conditions")
    void runsAPassedLambdaWhereTheHelperCallsIt() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Lambdas.class, "passed", "(II)V")).containsExactly(
                "Lambdas.lambda$passed$0: new IllegalArgumentException amount.over.limit if [p2 > p1, p2 != 0]");
    }

    @Test
    @DisplayName("A row read by id, its absence and its getter read in the request's terms")
    void readsARowByIdAndItsGetter() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Loans.class, "create", "(Ljava/lang/String;)V")).contains(
                "Loans.create: new IllegalArgumentException submitted.before.activation if [json(p1)[\"submittedOn\"]"
                        + " < p0.clients.findById(json(p1)[\"clientId\"]).orElseThrow(lambda Loans.lambda$create$0)"
                        + ".activatedOn]",
                "Loans.lambda$create$0: new IllegalArgumentException client.not.found"
                        + " if [p0.clients.findById(json(p1)[\"clientId\"]).isEmpty() == 1]");
    }

    @Test
    @DisplayName("A lookup, a parse and a date read stay calls on the request's values, for running the method")
    void keepsCallsOnlyTheApplicationsCodeDecides() throws AnalyzerException {
        assertThat(Analysed.pathsOf(Parsing.class, "create", "(Ljava/lang/String;)V")).contains(
                "Parsing.create: new IllegalArgumentException kind.invalid"
                        + " if [Parsing$Kind.fromCode(json(p1)[\"kind\"]) == null]",
                "Parsing.date: new IllegalArgumentException date.invalid if [LocalDate.parse(json(p1)[\"date\"],"
                        + " DateTimeFormatter.ofPattern(json(p1)[\"dateFormat\"], Locale.ENGLISH))"
                        + " throws \"DateTimeParseException\"]");
    }
}
