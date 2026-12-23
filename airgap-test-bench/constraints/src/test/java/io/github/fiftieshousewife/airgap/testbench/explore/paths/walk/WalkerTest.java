package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Checked;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Collected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Dated;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Handler;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.JsonBody;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Kinds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Mapped;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Mappings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Ordered;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Parsed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Parsing;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Lambdas;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Ruled;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Supported;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

class WalkerTest {

    static final List<Class<?>> FIXTURES = Arrays.asList(Handler.class, Loans.class, Mapped.class, Lambdas.class,
            JsonBody.class, Dated.class, Kinds.class, Collected.class, Parsed.class, Supported.class, Ordered.class,
            Checked.class, Thrown.class, Mappings.class);

    @Test
    @DisplayName("The paths to each error site in the fixtures' methods are those the spike found")
    void findsThePathsTheSpikeFound() throws IOException {
        assertThat(dump()).isEqualTo(expected());
    }

    @Test
    @DisplayName("A comparison with a static method's constant reads the constant the method returns")
    void readsTheConstantAStaticMethodReturns() {
        assertThat(WalkFixtures.paths(Handler.class, "limited", "(I)V"))
                .singleElement()
                .extracting(p -> p.getConditions().get(0).toString())
                .isEqualTo("p1 > 500");
    }

    @Test
    @DisplayName("A key read from an enum constant's getter is the text its constructor was given")
    void readsAKeyFromAnEnumConstantsGetter() {
        assertThat(WalkFixtures.walker().constants().of(Type.getInternalName(Ruled.Param.class), "FUND_MAPPINGS",
                        "value"))
                .hasToString("\"fundMappings\"");
    }

    @Test
    @DisplayName("An enum's constructor stores the argument after the constant's name and position in its field")
    void readsWhatAnEnumsConstructorStores() {
        assertThat(WalkFixtures.walker().summary(new MethodRef(Type.getInternalName(Ruled.Param.class), "<init>",
                                "(Ljava/lang/String;ILjava/lang/String;)V"), 1)
                        .getStores())
                .hasToString("{value=p3}");
    }

    @Test
    @DisplayName("An enum's static initializer is read for the value its constructor stores")
    void readsAnEnumsStaticInitializer() throws AnalyzerException {
        assertThat(new ConstantFields(WalkFixtures.walker(), Type.getInternalName(Ruled.Param.class))
                        .of("FUND_MAPPINGS", "value"))
                .hasToString("\"fundMappings\"");
    }

    @Test
    @DisplayName("A method of an object passed on as a reference is followed when the reference is called")
    void followsAMethodReferencePassedOn() {
        assertThat(WalkFixtures.paths(Lambdas.class, "referred",
                        "(Lio/github/fiftieshousewife/airgap/testbench/explore/paths/fixture/calls/Lambdas$Limits;I)V"))
                .extracting(WalkFixtures::described)
                .anySatisfy(p -> assertThat(p).contains("amount.over.most", "p2 > p1.most"));
    }

    @Test
    @DisplayName("A check on the items of a list built from the body's array keeps the conditions on each item")
    void keepsTheConditionsOnAListBuiltFromTheBody() {
        assertThat(WalkFixtures.paths(Mappings.class, "create", "(Ljava/lang/String;)V"))
                .extracting(WalkFixtures::described)
                .filteredOn(p -> p.contains("reason.invalid"))
                .allSatisfy(p -> assertThat(p)
                        .contains("isEmpty() == 0", "find(body[reasonMappings[].reasonId]) == null"));
    }

    @Test
    @DisplayName("A method that builds a list from its argument's items returns that list")
    void returnsAListBuiltFromAnArgument() {
        assertThat(WalkFixtures.walker().summary(new MethodRef(Type.getInternalName(Mappings.class), "readItems",
                                "(Lcom/google/gson/JsonArray;)Ljava/util/List;"), 1)
                        .getReturned())
                .hasToString("collection{either[p0[]]}");
    }

    @Test
    @DisplayName("A catch of a checked exception is reached only through a call that declares it")
    void catchesACheckedExceptionOnlyFromACallThatDeclaresIt() {
        assertThat(WalkFixtures.paths(Parsing.class, "create", "(Ljava/lang/String;)V").stream()
                        .map(WalkFixtures::described)
                        .filter(p -> p.contains("amount.invalid")))
                .isNotEmpty()
                .allSatisfy(p -> assertThat(p).contains(".parse(body[amount]).intValue() throws ParseException")
                        .doesNotContain(".get(\"amount\") throws"));
    }

    static String dump() {
        return FIXTURES.stream()
                .flatMap(type -> WalkFixtures.walker().node(Type.getInternalName(type)).methods.stream()
                        .filter(WalkerTest::isHandler)
                        .map(m -> described(type, m)))
                .collect(Collectors.joining());
    }

    private static boolean isHandler(final MethodNode m) {
        return !m.name.startsWith("<") && !m.name.startsWith("lambda$");
    }

    private static String described(final Class<?> type, final MethodNode m) {
        return "== " + type.getSimpleName() + "." + m.name + m.desc + "\n"
                + WalkFixtures.paths(type, m.name, m.desc).stream()
                        .map(p -> "   " + WalkFixtures.described(p) + "\n")
                        .collect(Collectors.joining());
    }

    private static String expected() throws IOException {
        try (InputStream in = WalkerTest.class.getResourceAsStream("fixture-paths.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
