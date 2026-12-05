package mod.azure.atomicdawn.terminal.action;

@FunctionalInterface
public interface TerminalAction<C extends TerminalActionConfig> {

    TerminalActionResult execute(TerminalActionContext context, C config);
}
