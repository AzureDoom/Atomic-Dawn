package mod.azure.atomicdawn.terminal;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.command.TerminalCommands;
import mod.azure.atomicdawn.terminal.definition.TerminalDefinitionManager;
import mod.azure.atomicdawn.terminal.hacking.TerminalHackService;
import mod.azure.atomicdawn.terminal.session.TerminalSessionManager;

@SuppressWarnings("unused")
@EventBusSubscriber(modid = AtomicDawn.MOD_ID)
public final class TerminalEvents {

    private TerminalEvents() {}

    @SubscribeEvent
    public static void onAddReloadListeners(AddServerReloadListenersEvent event) {
        event.addListener(
            TerminalDefinitionManager.ID,
            new TerminalDefinitionManager(
                generation -> TerminalSessionManager.invalidateAll("terminal.atomicdawn.reloaded")
            )
        );
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        TerminalSessionManager.tick(server, TerminalService::check);
        TerminalHackService.tick(server);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TerminalSessionManager.forget(event.getEntity().getUUID());
        TerminalSetup.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        TerminalSetup.onRightClickBlock(event);
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TerminalSessionManager.close(player, "terminal.atomicdawn.closed");
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TerminalSessionManager.close(player, "terminal.atomicdawn.closed");
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        TerminalSessionManager.clear();
        TerminalHackService.clear();
        TerminalSetup.clear();
        TerminalDefinitionManager.clear();
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        TerminalCommands.register(event.getDispatcher());
    }
}
