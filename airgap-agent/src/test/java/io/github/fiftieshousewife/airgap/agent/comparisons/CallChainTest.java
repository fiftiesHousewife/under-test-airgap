package io.github.fiftieshousewife.airgap.agent.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CallChainTest {

    private static final String PRODUCT = Product.class.getName();

    @TempDir
    Path folder;

    @Test
    @DisplayName("A comparison in a method the application's code called is kept with the method that called it")
    void keepsTheCallThatLedToAComparison() throws IOException, ReflectiveOperationException {
        assertThat(calledFrom("typed", "LOAN")).containsExactly("\"" + PRODUCT + ".typed\"");
    }

    @Test
    @DisplayName("A comparison in the method a request entered first was led to by no call of the application's")
    void keepsNoCallForTheFirstMethod() throws IOException, ReflectiveOperationException {
        assertThat(calledFrom("required", "c1")).containsExactly("null");
    }

    @Test
    @DisplayName("A method a throw left gives up its place, so the next comparison is kept with its own caller")
    void givesUpAPlaceAThrowLeft() throws IOException, ReflectiveOperationException {
        assertThat(calledFrom("guarded", "LOAN")).containsExactly(
                "\"" + PRODUCT + ".guarded\"", "\"" + PRODUCT + ".guarded\"");
    }

    private List<String> calledFrom(final String method, final String argument)
            throws IOException, ReflectiveOperationException {
        return ProductCalls.comparisonsOf(folder, (product, made) -> product.getMethod(method, String.class)
                .invoke(made, argument))
                .stream()
                .map(line -> line.substring(line.indexOf("\"calledFrom\":") + "\"calledFrom\":".length(),
                        line.length() - 1))
                .collect(Collectors.toList());
    }

    @Test
    @DisplayName("A comparison in a method a constructor calls before the constructor it calls first is kept with it")
    void keepsTheConstructorThatCalledBeforeItsObjectWasBuilt() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> built = ComparisonsTest.rewritten(Built.class);
        ComparisonsTest.inRequest("r6", () -> built.getConstructor(String.class).newInstance("code"));
        assertThat(RecordedLines.of(folder, "r6")).singleElement().asString()
                .endsWith("\"calledFrom\":\"" + Built.class.getName() + ".<init>\"}");
    }

    @Test
    @DisplayName("A constructor that threw before its object was built leaves no place for the next request")
    void leavesNoPlaceForTheNextRequest() throws IOException, ReflectiveOperationException {
        Comparisons.open(folder.resolve("calls.jsonl"), "test-bench");
        final Class<?> built = ComparisonsTest.rewritten(Built.class);
        ComparisonsTest.inRequest("r7", () -> builtWithNoCode(built));
        assertThat(calledFrom("required", "c1")).containsExactly("null");
    }

    private static void builtWithNoCode(final Class<?> built) throws ReflectiveOperationException {
        try {
            built.getConstructor(String.class).newInstance((Object) null);
        } catch (InvocationTargetException refused) {
            assertThat(refused).hasCauseInstanceOf(IllegalArgumentException.class);
        }
    }
}
