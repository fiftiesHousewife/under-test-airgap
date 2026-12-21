package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

public class Commands {

    public void createLoan(final Bus bus, final int amount) {
        bus.handle(new Command("LOAN", "CREATE", amount));
    }

    @Retention(RetentionPolicy.RUNTIME)
    public @interface HandlesCommand {
        String entity();

        String action();
    }

    public static final class Command {

        final int amount;

        public Command(final String entity, final String action, final int amount) {
            this.amount = amount;
        }
    }

    public interface Bus {
        void handle(Command command);
    }

    @HandlesCommand(entity = "LOAN", action = "CREATE")
    public static final class CreateLoan implements Bus {
        @Override
        public void handle(final Command command) {
            if (command.amount > 100) {
                throw new IllegalArgumentException("loan.amount");
            }
        }
    }

    @HandlesCommand(entity = "LOAN", action = "DELETE")
    public static final class DeleteLoan implements Bus {
        @Override
        public void handle(final Command command) {
            throw new IllegalStateException("loan.delete");
        }
    }

    @HandlesCommand(entity = "CLIENT", action = "CREATE")
    public static final class CreateClient implements Bus {
        @Override
        public void handle(final Command command) {
            throw new IllegalStateException("client.create");
        }
    }

    @HandlesCommand(entity = "CLIENT", action = "DELETE")
    public static final class DeleteClient implements Bus {
        @Override
        public void handle(final Command command) {
            throw new IllegalStateException("client.delete");
        }
    }
}
