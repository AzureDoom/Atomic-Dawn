package mod.azure.atomicdawn.terminal.action;

import java.util.List;
import java.util.function.Consumer;

public interface TerminalActionConfig {

    TerminalActionType<?> type();

    default void validate(Consumer<String> errors) {}

    default List<String> targets() {
        return List.of();
    }
}
