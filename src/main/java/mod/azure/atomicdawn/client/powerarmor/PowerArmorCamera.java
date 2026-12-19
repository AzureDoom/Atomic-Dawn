package mod.azure.atomicdawn.client.powerarmor;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorTransition;

@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class PowerArmorCamera {

    private static final int NONE = -1;

    private static final float ZOOM_TICKS = 14F;

    private static final float ZOOM_START = 0.35F;

    private static int armorId = NONE;

    @Nullable
    private static CameraType previous;

    private PowerArmorCamera() {}

    private static boolean forcing(@Nullable PowerArmorEntity armor) {
        if (armor == null) {
            return false;
        }
        var transition = armor.transition();
        return transition == PowerArmorTransition.ENTERING || transition == PowerArmorTransition.EXITING;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.level == null) {
            reset(minecraft, false);
            return;
        }
        if (armorId == NONE) {
            if (player.getVehicle() instanceof PowerArmorEntity armor && forcing(armor)) {
                armorId = armor.getId();
                previous = minecraft.options.getCameraType();
                force(minecraft);
            }
            return;
        }
        var entity = minecraft.level.getEntity(armorId);
        var armor = entity instanceof PowerArmorEntity found ? found : null;
        if (!forcing(armor)) {
            reset(minecraft, true);
            return;
        }
        force(minecraft);
    }

    private static void force(Minecraft minecraft) {
        if (minecraft.options.getCameraType().isFirstPerson()) {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    private static void reset(Minecraft minecraft, boolean restore) {
        if (restore && previous != null) {
            minecraft.options.setCameraType(previous);
        }
        previous = null;
        armorId = NONE;
    }

    @SubscribeEvent
    public static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        var minecraft = Minecraft.getInstance();
        if (armorId == NONE || previous == null || !previous.isFirstPerson() || minecraft.level == null) {
            return;
        }
        if (!(minecraft.level.getEntity(armorId) instanceof PowerArmorEntity armor) || !forcing(armor)) {
            return;
        }
        var partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var ticks = armor.transitionSeconds(partialTick) * 20F;
        var remaining = armor.transition().duration() - ticks;
        var progress = Math.clamp(Math.min(ticks, remaining) / ZOOM_TICKS, 0F, 1F);
        var eased = progress * progress * (3F - 2F * progress);
        event.setDistance(Mth.lerp(eased, ZOOM_START, event.getDistance()));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset(Minecraft.getInstance(), true);
    }
}
