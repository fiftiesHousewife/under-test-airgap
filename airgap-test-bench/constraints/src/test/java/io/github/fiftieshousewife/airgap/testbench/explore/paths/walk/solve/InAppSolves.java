package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Dated;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.JsonBody;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Loans;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Ordered;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Supported;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Type;

final class InAppSolves {

    static final String TEXT_HANDLER = "(Ljava/lang/String;)V";

    private InAppSolves() {
    }

    static List<Object[]> cases() throws ReflectiveOperationException {
        return Arrays.asList(
                new Object[] {loans(), "create", "{\"clientId\":9,\"submittedOn\":1}"},
                new Object[] {new Ordered(), "create", "{\"a\":1,\"b\":0,\"c\":0}"},
                new Object[] {new Supported(), "create", "{\"name\":\"x\",\"other\":1}"},
                new Object[] {new JsonBody(), "submit",
                    "{\"name\":\"x\",\"address\":{\"city\":\"\"},\"lines\":[{\"amount\":500}]}"},
                new Object[] {dated(), "create",
                    "{\"clientId\":2,\"submittedOnDate\":\"01 January 2024\",\"dateFormat\":\"dd MMMM yyyy\"}"});
    }

    @SuppressWarnings("unchecked")
    static synchronized String solved(final Object handler, final String name, final String start) {
        final String owner = Type.getInternalName(handler.getClass());
        final HandlerCall call = HandlerCall.builder()
                .app(InAppSolves.class.getClassLoader())
                .self(handler)
                .realArgs(Collections.singletonMap(1, start))
                .build();
        final Solve solve = new Solve(new InAppSolver(WalkFixtures.walker()), call, Sessions.DISCARDED);
        solve.forgetEarlierSolves();
        solve.bodyAt = solve.bodySlot(owner, name, TEXT_HANDLER);
        solve.body = (Map<String, Object>) JsonText.parseKeepingWholeNumbers(start);
        solve.solving.solve(solve.walker.paths(owner, name, TEXT_HANDLER));
        final StringBuilder out = new StringBuilder("== ").append(handler.getClass().getSimpleName())
                .append(" -> ")
                .append(JsonWriting.of(solve.body))
                .append('\n');
        solve.log.forEach(line -> out.append("   ").append(line).append('\n'));
        return out.toString();
    }

    static Loans loans() throws ReflectiveOperationException {
        final Loans.Client client = new Loans.Client();
        set(client, "activatedOn", 5);
        return new Loans(id -> id == 3 ? Optional.of(client) : Optional.empty());
    }

    static Dated dated() throws ReflectiveOperationException {
        final Dated.Client client = new Dated.Client();
        set(client, "activationDate", LocalDate.of(2024, 3, 10));
        return new Dated(id -> id == 2 ? Optional.of(client) : Optional.empty());
    }

    @SuppressForbidden("Sets a fixture's private field, as the application's framework would")
    static void set(final Object on, final String name, final Object value)
            throws ReflectiveOperationException {
        final Field f = on.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(on, value);
    }
}
