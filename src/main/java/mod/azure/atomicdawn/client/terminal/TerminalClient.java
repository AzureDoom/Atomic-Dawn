package mod.azure.atomicdawn.client.terminal;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import mod.azure.atomicdawn.network.TerminalClosePayload;
import mod.azure.atomicdawn.network.TerminalHackPayload;
import mod.azure.atomicdawn.network.TerminalOpenPayload;
import mod.azure.atomicdawn.network.TerminalPagePayload;
import mod.azure.atomicdawn.network.TerminalRequestPayload;
import mod.azure.atomicdawn.network.TerminalResultPayload;

public final class TerminalClient {

    private TerminalClient() {}

    public static void onOpen(TerminalOpenPayload payload) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        minecraft.gui.setScreen(new TerminalScreen(payload));
    }

    public static void onPage(TerminalPagePayload payload) {
        var screen = screen(payload.token());
        if (screen != null) {
            screen.onPage(payload);
        }
    }

    public static void onHack(TerminalHackPayload payload) {
        var screen = screen(payload.token());
        if (screen != null) {
            screen.onHack(payload);
        }
    }

    public static void onResult(TerminalResultPayload payload) {
        var screen = screen(payload.token());
        if (screen != null) {
            screen.onResult(payload);
        }
    }

    public static void onClose(TerminalClosePayload payload) {
        var screen = screen(payload.token());
        if (screen != null) {
            screen.serverClosed(payload);
        }
    }

    public static void send(int token, TerminalRequestPayload.Action action, int index) {
        ClientPacketDistributor.sendToServer(new TerminalRequestPayload(token, action, index));
    }

    private static TerminalScreen screen(int token) {
        if (Minecraft.getInstance().gui.screen() instanceof TerminalScreen screen && screen.token() == token) {
            return screen;
        }
        return null;
    }
}
