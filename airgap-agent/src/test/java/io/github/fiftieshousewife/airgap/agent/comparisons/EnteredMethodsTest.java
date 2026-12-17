package io.github.fiftieshousewife.airgap.agent.comparisons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A thread keeps the methods its request enters, once each, in order, the latest only, and gives them once")
class EnteredMethodsTest {

    @Test
    @DisplayName("Each method is kept once, in the order last entered")
    void keepsEachMethodOnceInTheOrderLastEntered() {
        final EnteredMethods entered = new EnteredMethods();
        entered.add("r1", 3);
        entered.add("r1", 1);
        entered.add("r1", 3);
        assertThat(entered.takeFor("r1")).containsExactly(1, 3);
    }

    @Test
    @DisplayName("A method entered first and again just before the end is kept past 5,000 others")
    void keepsAMethodEnteredAgainLate() {
        final EnteredMethods entered = new EnteredMethods();
        entered.add("r1", -1);
        for (int number = 0; number < 5000; number++) {
            entered.add("r1", number == 4990 ? -1 : number);
        }
        assertThat(entered.takeFor("r1")).contains(-1);
    }

    @Test
    @DisplayName("Past 5,000 methods the least recently entered are let go, as the methods that throw are entered late")
    void keepsTheLatestMethods() {
        final EnteredMethods entered = new EnteredMethods();
        for (int number = 0; number < 5002; number++) {
            entered.add("r1", number);
        }
        final List<Integer> taken = entered.takeFor("r1");
        assertAll(
                () -> assertThat(taken).hasSize(5000),
                () -> assertThat(taken.get(0)).isEqualTo(2),
                () -> assertThat(taken.get(4999)).isEqualTo(5001));
    }

    @Test
    @DisplayName("A request of another id starts again, and the methods are given only to the request they were for")
    void startsAgainForAnotherRequest() {
        final EnteredMethods entered = new EnteredMethods();
        entered.add("r1", 1);
        entered.add("r2", 2);
        assertAll(
                () -> assertThat(entered.takeFor("r1")).isEmpty(),
                () -> assertThat(entered.takeFor("r2")).containsExactly(2));
    }

    @Test
    @DisplayName("The methods are given once: a second take finds none")
    void givesTheMethodsOnce() {
        final EnteredMethods entered = new EnteredMethods();
        entered.add("r1", 1);
        entered.takeFor("r1");
        assertThat(entered.takeFor("r1")).isEmpty();
    }

    @Test
    @DisplayName("Each method's number finds its name")
    void findsEachMethodsNameByItsNumber() {
        final int first = MethodNames.add("a.B.c()V");
        final int second = MethodNames.add("a.B.d(I)V");
        assertAll(
                () -> assertThat(MethodNames.get(first)).isEqualTo("a.B.c()V"),
                () -> assertThat(MethodNames.get(second)).isEqualTo("a.B.d(I)V"));
    }
}
