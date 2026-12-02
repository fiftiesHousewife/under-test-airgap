package io.github.fiftieshousewife.airgap.agent;

import static net.bytebuddy.matcher.ElementMatchers.hasSuperType;
import static net.bytebuddy.matcher.ElementMatchers.isAbstract;
import static net.bytebuddy.matcher.ElementMatchers.isConstructor;
import static net.bytebuddy.matcher.ElementMatchers.isInterface;
import static net.bytebuddy.matcher.ElementMatchers.isNative;
import static net.bytebuddy.matcher.ElementMatchers.isStatic;
import static net.bytebuddy.matcher.ElementMatchers.nameContains;
import static net.bytebuddy.matcher.ElementMatchers.nameStartsWith;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.namedOneOf;
import static net.bytebuddy.matcher.ElementMatchers.not;
import static net.bytebuddy.matcher.ElementMatchers.takesArgument;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import io.github.fiftieshousewife.airgap.agent.advice.application.CucumberScenarioAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.DriverConnectAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.FeignDecoderAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.JUnit4FinishAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.JUnit4StartAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.RendezvousListenerAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.RendezvousSendAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.RendezvousTransportAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.RestClientAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.RestTemplateAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.SpringEnvironmentAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.SpringRefreshAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.SpringRunAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.StatementSqlAdvice;
import io.github.fiftieshousewife.airgap.agent.advice.application.WebClientAdvice;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.dynamic.ClassFileLocator;

// Hooks in the application's own classes, rewritten if and when it loads them, so a JVM without them has nothing to
// check at start; they're proved by the agent's tests on every JDK instead. JUnit 4's RunNotifier, which every JUnit 4
// runner reports through (Surefire's JUnit 4 provider, Gradle's, the Vintage engine, an IDE's), names the test behind
// each call. Spring's environments, its contexts' refresh and Spring Boot's run tell the report which setting and
// profiles a call was made under, and whether Spring was starting; a production profile stops a context starting.
// TIBCO Rendezvous's transports, sends and listeners are decided themselves, since their daemon on the machine itself
// carries their messages to the network, where the network hooks see only loopback. Cucumber's runner names each
// scenario, by feature file and line, as the test behind calls made while it runs, its object factory's start included.
// Spring's RestTemplate, RestClient and WebClient, and Feign's decoders, note what each answer is read into, for the
// local-start loop's stand-in servers (see ParsedAnswers); a Feign decoder is any class named like one that is one.
// Every JDBC connection and statement records the SQL it is sent (see SqlRecord).
final class ApplicationHooks {

    static final String RUN_NOTIFIER = "org.junit.runner.notification.RunNotifier";
    private static final String RENDEZVOUS = "com.tibco.tibrv.";

    private ApplicationHooks() {
    }

    static AgentBuilder addTo(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        return withSql(withJdbc(withClients(withCucumber(withRendezvous(withSpring(withJUnit4(builder, adviceFiles),
                adviceFiles), adviceFiles), adviceFiles), adviceFiles), adviceFiles), adviceFiles);
    }

    // Each JDBC connection's and statement's methods that are sent SQL, for recording it (see SqlRecord); the agent's
    // own classes, and interfaces, excepted
    private static AgentBuilder withSql(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice sql = Advice.to(StatementSqlAdvice.class, adviceFiles);
        return builder.type(hasSuperType(namedOneOf("java.sql.Connection", "java.sql.Statement"))
                        .and(not(isInterface())).and(not(nameStartsWith("io.github.fiftieshousewife.airgap."))))
                .transform((type, description, loader, module, domain) -> type.visit(sql.on(namedOneOf(
                        "prepareStatement", "prepareCall", "nativeSQL", "execute", "executeQuery", "executeUpdate",
                        "executeLargeUpdate", "addBatch").and(takesArgument(0, String.class)).and(not(isAbstract())))));
    }

    // Each JDBC driver's connect, for the local-start loop's database stand-ins (see JdbcRedirects); H2's own excepted
    private static AgentBuilder withJdbc(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice connect = Advice.to(DriverConnectAdvice.class, adviceFiles);
        return builder.type(hasSuperType(named("java.sql.Driver")).and(not(isInterface()))
                        .and(not(nameStartsWith("org.h2."))))
                .transform((type, description, loader, module, domain) -> type
                        .visit(connect.on(named("connect").and(takesArguments(2)).and(not(isAbstract())))));
    }

    private static AgentBuilder withJUnit4(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice started = Advice.to(JUnit4StartAdvice.class, adviceFiles);
        final Advice finished = Advice.to(JUnit4FinishAdvice.class, adviceFiles);
        return builder.type(named(RUN_NOTIFIER))
                .transform((type, description, loader, module, domain) -> type
                        .visit(started.on(named("fireTestStarted").and(takesArguments(1))))
                        .visit(finished.on(named("fireTestFinished").and(takesArguments(1)))));
    }

    private static AgentBuilder withSpring(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice environment = Advice.to(SpringEnvironmentAdvice.class, adviceFiles);
        final Advice refresh = Advice.to(SpringRefreshAdvice.class, adviceFiles);
        final Advice run = Advice.to(SpringRunAdvice.class, adviceFiles);
        final Advice restTemplate = Advice.to(RestTemplateAdvice.class, adviceFiles);
        return builder
                .type(named("org.springframework.web.client.RestTemplate"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(restTemplate.on(named("doExecute").and(not(isAbstract())))))
                .type(named("org.springframework.core.env.AbstractEnvironment"))
                .transform((type, description, loader, module, domain) -> type.visit(environment.on(isConstructor())))
                .type(named("org.springframework.context.support.AbstractApplicationContext"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(refresh.on(named("refresh").and(takesArguments(0)))))
                .type(named("org.springframework.boot.SpringApplication"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(run.on(named("run").and(takesArguments(String[].class)).and(not(isStatic())))));
    }

    private static AgentBuilder withClients(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice restClient = Advice.to(RestClientAdvice.class, adviceFiles);
        final Advice webClient = Advice.to(WebClientAdvice.class, adviceFiles);
        final Advice feign = Advice.to(FeignDecoderAdvice.class, adviceFiles);
        return builder
                .type(named("org.springframework.web.client.DefaultRestClient$DefaultResponseSpec"))
                .transform((type, description, loader, module, domain) -> type
                        .visit(restClient.on(namedOneOf("body", "toEntity").and(takesArguments(1)))))
                .type(named("org.springframework.web.reactive.function.client.DefaultWebClient$DefaultResponseSpec"))
                .transform((type, description, loader, module, domain) -> type.visit(webClient.on(
                        namedOneOf("bodyToMono", "bodyToFlux", "toEntity", "toEntityList", "toEntityFlux")
                                .and(takesArguments(1)))))
                .type(nameContains("Decoder").and(not(isInterface())).and(hasSuperType(named("feign.codec.Decoder"))))
                .transform((type, description, loader, module, domain) -> type
                        .visit(feign.on(named("decode").and(takesArguments(2)).and(not(isAbstract())))));
    }

    private static AgentBuilder withCucumber(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice scenario = Advice.to(CucumberScenarioAdvice.class, adviceFiles);
        return builder
                .type(namedOneOf("io.cucumber.core.runner.Runner", "cucumber.runner.Runner"))
                .transform((type, description, loader, module, domain) -> type.visit(scenario.on(
                        named("runPickle").and(takesArguments(1)))));
    }

    private static AgentBuilder withRendezvous(final AgentBuilder builder, final ClassFileLocator adviceFiles) {
        final Advice transport = Advice.to(RendezvousTransportAdvice.class, adviceFiles);
        final Advice send = Advice.to(RendezvousSendAdvice.class, adviceFiles);
        final Advice listener = Advice.to(RendezvousListenerAdvice.class, adviceFiles);
        return builder
                .type(named(RENDEZVOUS + "TibrvRvdTransport"))
                .transform((type, description, loader, module, domain) -> type.visit(transport.on(isConstructor())))
                .type(nameStartsWith(RENDEZVOUS).and(hasSuperType(named(RENDEZVOUS + "TibrvTransport"))))
                .transform((type, description, loader, module, domain) -> type.visit(send.on(
                        namedOneOf("send", "sendReply", "sendRequest").and(not(isAbstract())).and(not(isNative())))))
                .type(named(RENDEZVOUS + "TibrvListener"))
                .transform((type, description, loader, module, domain) -> type.visit(listener.on(isConstructor())));
    }
}
