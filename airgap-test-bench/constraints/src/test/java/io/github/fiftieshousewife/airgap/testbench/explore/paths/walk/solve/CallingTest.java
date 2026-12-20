package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Reflected;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Reflecting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Thrown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.StaticRead;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

class CallingTest {

    private static final CallTo ANY = CallTo.builder()
            .owner("java/lang/Object")
            .name("any")
            .descriptor("()V")
            .receiver(null)
            .arguments(Collections.emptyList())
            .build();

    @Test
    @DisplayName("Equality, emptiness, size and membership are judged by their meaning")
    void judgesCollectionsByMeaning() {
        assertAll(
                () -> assertThat(KnownCalls.answer(true, "equals", args(1))).isEqualTo(true),
                () -> assertThat(KnownCalls.answer("", "isEmpty", args())).isEqualTo(true),
                () -> assertThat(KnownCalls.answer(args(1), "isEmpty", args())).isEqualTo(false),
                () -> assertThat(KnownCalls.answer(Collections.emptyMap(), "isEmpty", args())).isEqualTo(true),
                () -> assertThat(KnownCalls.answer(args(1, 2), "size", args())).isEqualTo(2),
                () -> assertThat(KnownCalls.answer(args(1L, 2L), "contains", args(2.0))).isEqualTo(true),
                () -> assertThat(KnownCalls.answer(args("3"), "contains", args(3L))).isEqualTo(true),
                () -> assertThat(KnownCalls.answer(args(1L), "contains", args(4L))).isEqualTo(false));
    }

    @Test
    @DisplayName("A JSON tree's questions are answered on the body's maps and lists")
    void answersJsonTreesOnTheBody() {
        assertAll(
                () -> assertThat(KnownCalls.answer(Collections.emptyMap(), "isJsonObject", args())).isEqualTo(true),
                () -> assertThat(KnownCalls.answer(args(), "isJsonArray", args())).isEqualTo(true),
                () -> assertThat(KnownCalls.answer(null, "isJsonNull", args())).isEqualTo(true),
                () -> assertThat(KnownCalls.answer("x", "isJsonPrimitive", args())).isEqualTo(true),
                () -> assertThat(KnownCalls.answer(5L, "isNumber", args())).isEqualTo(true),
                () -> assertThat(KnownCalls.answer("5", "isNumber", args())).isEqualTo(false),
                () -> assertThat(KnownCalls.answer("5", "isString", args())).isEqualTo(true),
                () -> assertThat(KnownCalls.answer(false, "isBoolean", args())).isEqualTo(true),
                () -> assertThat(KnownCalls.answer("true", "getAsBoolean", args())).isEqualTo(true),
                () -> assertThat(KnownCalls.answer(args(5L), "next", args())).isEqualTo(5L),
                () -> assertThat(KnownCalls.answer(args(), "hasNext", args())).isEqualTo(false),
                () -> assertThat(KnownCalls.answer(DayOfWeek.MONDAY, "name", args())).isEqualTo("MONDAY"),
                () -> assertThat(KnownCalls.answer("row", "anything", args())).isSameAs(Solve.UNKNOWN));
    }

    @Test
    @DisplayName("Any other method is run on the object by reflection, and what it throws is kept")
    void runsOtherMethodsByReflection() {
        final Reflecting f = Sessions.on("{}").reflecting;
        assertAll(
                () -> assertThat(f.invoke("abc", "toUpperCase", args())).isEqualTo("ABC"),
                () -> assertThat(f.invoke("abc", "charAt", args(9))).isInstanceOf(Thrown.class),
                () -> assertThat(f.invoke(args(), "size", args())).isSameAs(Solve.UNKNOWN),
                () -> assertThat(f.invoke("abc", "noSuchMethod", args())).isSameAs(Solve.UNKNOWN),
                () -> assertThat(f.probed()).isEmpty());
    }

    @Test
    @DisplayName("A static method and a constructor are found by their descriptor and run")
    void runsStaticMethodsAndConstructors() {
        final Reflecting f = Sessions.on("{}").reflecting;
        assertAll(
                () -> assertThat(f.probe(call("java/lang/Integer", "parseInt", "(Ljava/lang/String;)I"), args("12")))
                        .isEqualTo(12),
                () -> assertThat(f.probe(call("java/lang/Integer", "parseInt", "(Ljava/lang/String;)I"), args("x")))
                        .isInstanceOf(Thrown.class),
                () -> assertThat(String.valueOf(
                        f.instances.construct("java/lang/StringBuilder", "(Ljava/lang/String;)V", args("a"))))
                        .isEqualTo("a"),
                () -> assertThat(f.probed()).containsExactly("Integer.parseInt"));
    }

    @Test
    @DisplayName("A field is read from the object, and a static field from its class")
    void readsFields() {
        final Reflecting f = Sessions.on("{}").reflecting;
        assertAll(
                () -> assertThat(f.instances.field(new Holder(), "held")).isEqualTo("kept"),
                () -> assertThat(f.instances.field(new Holder(), "missing")).isSameAs(Solve.UNKNOWN),
                () -> assertThat(f.instances.staticField(new StaticRead("java/lang/Integer", "MAX_VALUE")))
                        .isEqualTo(Integer.MAX_VALUE));
    }

    @Test
    @DisplayName("Arguments are converted to the types the method takes")
    void convertsArguments() {
        final Reflecting f = Sessions.on("{}").reflecting;
        assertThat(Arrays.asList(f.convert(new Class<?>[] {String.class, long.class, int.class, Long.class},
                args(5L, "7", 3L, 9))))
                .containsExactly("5", 7L, 3, 9L);
    }

    @Test
    @DisplayName("A value's key is its text, a body's JSON, or another object's identity")
    void keysValues() {
        final Object other = new Object();
        assertAll(
                () -> assertThat(Calling.keyOf(Collections.singletonMap("a", 1L))).isEqualTo("{\"a\":1}"),
                () -> assertThat(Calling.keyOf(5L)).isEqualTo("5"),
                () -> assertThat(Calling.keyOf(other)).isEqualTo("@" + System.identityHashCode(other)),
                () -> assertThat(Calling.runKey(ANY, args("x", null)))
                        .isEqualTo("java/lang/Object.any()V|java.lang.String:x|null"),
                () -> assertThat(Reflected.arrayList(new int[] {1, 2})).containsExactly(1, 2),
                () -> assertThat(Reflected.thrown(new NullPointerException())).isSameAs(Solve.UNKNOWN));
    }

    private static CallTo call(final String owner, final String name, final String descriptor) {
        return CallTo.builder()
                .owner(owner)
                .name(name)
                .descriptor(descriptor)
                .receiver(null)
                .arguments(Collections.emptyList())
                .build();
    }

    private static List<Object> args(final Object... values) {
        return Arrays.asList(values);
    }

    static final class Holder {
        private final String held;

        Holder() {
            held = "kept";
        }

        @Override
        public String toString() {
            return held;
        }
    }
}
