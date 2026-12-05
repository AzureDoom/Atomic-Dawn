package mod.azure.atomicdawn.terminal.hacking;

public final class TerminalSecurity {

    public static final int MIN_LEVEL = 0;

    public static final int MAX_LEVEL = 3;

    private static final int[][] WORD_LENGTHS = { { 4, 5 }, { 6, 7 }, { 8, 9 }, { 10, 12 } };

    private static final String[] NAMES = { "novice", "advanced", "expert", "master" };

    private TerminalSecurity() {}

    public static int clamp(int level) {
        return Math.clamp(level, MIN_LEVEL, MAX_LEVEL);
    }

    public static int minLength(int level) {
        return WORD_LENGTHS[clamp(level)][0];
    }

    public static int maxLength(int level) {
        return WORD_LENGTHS[clamp(level)][1];
    }

    public static String name(int level) {
        return NAMES[clamp(level)];
    }

    public static String translationKey(int level) {
        return "terminal.atomicdawn.security." + name(level);
    }
}
