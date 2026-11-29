package mod.azure.atomicdawn.worldgen.settlement.integration;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.command.SettlementCommands;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementStructure;

@SuppressWarnings("unused")
@EventBusSubscriber(modid = AtomicDawn.MOD_ID)
public final class SettlementEvents {

    private static final int INTERVAL = 20;

    private SettlementEvents() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        SettlementCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getTickCount() % INTERVAL != 7) {
            return;
        }
        var discovery = SettlementDiscovery.enabled();
        for (var level : server.getAllLevels()) {
            var population = SettlementPopulation.enabled(level);
            if (!discovery && !population) {
                continue;
            }
            for (var player : level.players()) {
                if (player.isSpectator()) {
                    continue;
                }
                var hits = ADWorldgenUtil.structuresAt(level, player.blockPosition(), SettlementStructure.SETTLEMENTS);
                if (hits.isEmpty()) {
                    continue;
                }
                if (discovery) {
                    SettlementDiscovery.visit(player, hits);
                }
                if (population) {
                    SettlementPopulation.visit(level, player, hits);
                }
            }
        }
    }
}
