package mod.azure.atomicdawn.caps;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

import mod.azure.atomicdawn.AtomicDawn;

@SuppressWarnings("unused")
@EventBusSubscriber(modid = AtomicDawn.MOD_ID)
public final class CapsEvents {

    private CapsEvents() {}

    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Post event) {
        if (
            !(event.getPlayer() instanceof ServerPlayer player)
                || !AtomicDawn.CONFIG.common.economy.bottleCaps.CAPS_AUTO_DEPOSIT_PICKUPS
        ) {
            return;
        }
        var original = event.getOriginalStack();
        if (!CapsService.isCaps(original)) {
            return;
        }
        var remaining = event.getCurrentStack();
        var picked = original.getCount() - (CapsService.isCaps(remaining) ? remaining.getCount() : 0);
        if (picked <= 0) {
            return;
        }
        var removed = CapsService.removeFromInventory(player, Math.min(picked, CapsService.room(player)));
        CapsService.add(player, removed);
    }
}
