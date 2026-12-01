package io.github.fiftieshousewife.airgap.agent.spring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import org.junit.jupiter.api.Test;

// Which setting holds a call's address. Environment variables the shell sets about the running program aren't
// settings: _ holds the java binary's own path, which a JVM starting java, as Mockito's attach does, would otherwise
// seem to have read from it. A value naming the call's host with another port doesn't hold it: in
// spring-petclinic-microservices, Eureka's call to localhost:8761 was put down to the config server's localhost:8888.
class SpringSettingsTest {

    private static boolean holds(final String value, final String host, final int port) {
        return SpringSettings.holdingPattern(host, port).matcher(value).find();
    }

    @Test
    void holdsTheHostWithTheCallsPortOrNoneButNotAnother() {
        assertAll(
                () -> assertThat(holds("optional:configserver:http://localhost:8888/", "localhost", 8761))
                        .as("another port").isFalse(),
                () -> assertThat(holds("optional:configserver:http://localhost:8888/", "localhost", 8888))
                        .as("the call's port").isTrue(),
                () -> assertThat(holds("http://localhost:88881/", "localhost", 8888))
                        .as("a longer port").isFalse(),
                () -> assertThat(holds("https://Rates.Example.com/api", "rates.example.com", 443))
                        .as("no port, as a URL with its default").isTrue(),
                () -> assertThat(holds("mq.example.com", "mq.example.com", 5672))
                        .as("a host set apart from its port").isTrue(),
                () -> assertThat(holds("jdbc:postgresql://db.example.com:5432/orders", "db.example.com", -1))
                        .as("a call with no port, as a host lookup").isTrue());
    }

    @Test
    void leavesOutVariablesAboutTheProgramRunning() {
        assertAll(
                () -> assertThat(SpringSettings.isAboutTheProgram("_")).isTrue(),
                () -> assertThat(SpringSettings.isAboutTheProgram("JAVA_MAIN_CLASS_4242")).isTrue(),
                () -> assertThat(SpringSettings.isAboutTheProgram("DB_URL")).isFalse(),
                () -> assertThat(SpringSettings.isAboutTheProgram("spring.datasource.url")).isFalse());
    }
}
