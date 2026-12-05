package mod.azure.atomicdawn.terminal.action;

public record TerminalActionResult(
    boolean success,
    String messageKey,
    String argument
) {

    public static TerminalActionResult success(String messageKey) {
        return new TerminalActionResult(true, messageKey, "");
    }

    public static TerminalActionResult success(String messageKey, String argument) {
        return new TerminalActionResult(true, messageKey, argument);
    }

    public static TerminalActionResult failure(String messageKey) {
        return new TerminalActionResult(false, messageKey, "");
    }

    public static TerminalActionResult failure(String messageKey, String argument) {
        return new TerminalActionResult(false, messageKey, argument);
    }
}
