package mod.azure.atomicdawn.client.hud.fallout;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHudLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.powerarmor.PowerArmorClient;

@SuppressWarnings("unused")
@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class FalloutHudEvents {

    private FalloutHudEvents() {}

    @SubscribeEvent
    public static void onGuiLayer(RenderHudLayerEvent.Pre event) {
        var name = event.getName();
        if (
            (name.equals(VanillaHudLayers.PLAYER_HEALTH) && FalloutHud.health())
                || (name.equals(VanillaHudLayers.FOOD_LEVEL) && FalloutHud.food())
                || (name.equals(VanillaHudLayers.ARMOR_LEVEL) && FalloutHud.armor())
                || (name.equals(VanillaHudLayers.AIR_LEVEL) && FalloutHud.air() && !PowerArmorClient.inPowerArmor())
        ) {
            event.setCanceled(true);
        }
    }
}
