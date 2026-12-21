package mod.azure.atomicdawn.client.animation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.client.ClientWeaponState;
import mod.azure.atomicdawn.weapon.action.WeaponActions;
import mod.azure.atomicdawn.weapon.action.WeaponAnimations;
import mod.azure.atomicdawn.weapon.action.WeaponAnimations.Locomotion;
import mod.azure.atomicdawn.weapon.instance.Weapons;

@EventBusSubscriber(modid = AtomicDawn.MOD_ID, value = Dist.CLIENT)
public final class WeaponLocomotionDriver {

    private static final double MOVE_THRESHOLD_SQR = 0.0016;

    private static final int SETTLE_TICKS = 2;

    private static Locomotion current = Locomotion.IDLE;

    private static Locomotion pending = Locomotion.IDLE;

    private static int pendingTicks;

    private static int trackedSlot = -1;

    @Nullable
    private static Item trackedItem;

    private WeaponLocomotionDriver() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.level == null) {
            reset();
            trackedItem = null;
            trackedSlot = -1;
            return;
        }
        var stack = player.getMainHandItem();
        var slot = player.getInventory().getSelectedSlot();
        if (slot != trackedSlot || stack.getItem() != trackedItem) {
            trackedSlot = slot;
            trackedItem = stack.getItem();
            reset();
        }
        var definition = Weapons.definition(minecraft.level, stack);
        if (definition == null || !definition.animations().locomotion()) {
            reset();
            return;
        }
        var desired = settle(desired(player));
        var now = ClientWeaponState.now();
        var busy = WeaponActions.isAiming(player, stack)
            || ClientWeaponState.isReloading()
            || ClientWeaponState.isTriggerDown()
            || ClientWeaponState.isAnimationBusy(now)
            || (ClientWeaponState.isInspecting(now) && desired != Locomotion.SPRINT);
        if (busy) {
            current = Locomotion.IDLE;
            return;
        }
        if (desired == current) {
            return;
        }
        WeaponAnimations.locomotion(player, stack, current, desired);
        current = desired;
    }

    private static Locomotion desired(LocalPlayer player) {
        var mover = player.getVehicle() != null ? player.getVehicle() : player;
        var motion = mover.getDeltaMovement();
        if (motion.x * motion.x + motion.z * motion.z < MOVE_THRESHOLD_SQR) {
            return Locomotion.IDLE;
        }
        if (mover.isSprinting()) {
            return Locomotion.SPRINT;
        }
        if (!mover.onGround() && !mover.isInWater() && current != Locomotion.IDLE) {
            return current;
        }
        return Locomotion.WALK;
    }

    private static Locomotion settle(Locomotion target) {
        if (target != pending) {
            pending = target;
            pendingTicks = 0;
        } else if (pendingTicks < SETTLE_TICKS) {
            pendingTicks++;
        }
        return pendingTicks >= SETTLE_TICKS ? pending : current;
    }

    private static void reset() {
        current = Locomotion.IDLE;
        pending = Locomotion.IDLE;
        pendingTicks = 0;
    }
}
