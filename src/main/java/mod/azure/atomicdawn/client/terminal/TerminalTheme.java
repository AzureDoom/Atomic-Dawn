package mod.azure.atomicdawn.client.terminal;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.pipboy.PipBoyTheme;

public final class TerminalTheme {

    private static final int GREEN = 0x3DFF7A;

    private static final int AMBER = 0xFFB642;

    private TerminalTheme() {}

    public static int rgb() {
        return AtomicDawn.CONFIG.client.terminal.display.TERMINAL_AMBER ? AMBER : GREEN;
    }

    public static boolean reducedMotion() {
        return AtomicDawn.CONFIG.client.terminal.display.TERMINAL_REDUCED_MOTION;
    }

    public static int text() {
        return PipBoyTheme.scaled(rgb(), 1F, 0xFF);
    }

    public static int dim() {
        return PipBoyTheme.scaled(rgb(), 0.6F, 0xFF);
    }

    public static int faint() {
        return PipBoyTheme.scaled(rgb(), 0.3F, 0xFF);
    }

    public static int glow() {
        return PipBoyTheme.scaled(rgb(), 0.22F, 0x80);
    }

    public static int background() {
        return PipBoyTheme.scaled(rgb(), 0.045F, 0xFF);
    }

    public static int bezel() {
        return 0xFF1B1C17;
    }

    public static int casing() {
        return 0xFF6E6A55;
    }

    public static int casingLight() {
        return 0xFF8C8770;
    }

    public static int casingDark() {
        return 0xFF46432F;
    }

    public static int bezelEdge() {
        return 0xFF0B0C09;
    }

    public static int warn() {
        return AtomicDawn.CONFIG.client.terminal.display.TERMINAL_AMBER ? 0xFFFF6C5A : 0xFFFFB13C;
    }

    public static int bad() {
        return 0xFFFF6C5A;
    }
}
