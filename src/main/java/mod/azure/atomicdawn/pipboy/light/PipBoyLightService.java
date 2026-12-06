package mod.azure.atomicdawn.pipboy.light;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.network.DynamicLightPayload;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorUpgradeEvents;

public final class PipBoyLightService {

    private static final Set<UUID> LIT = new HashSet<>();

    private static final Map<UUID, Integer> COLORS = new HashMap<>();

    private PipBoyLightService() {}

    public static void setColor(ServerPlayer player, Identifier target) {
        var path = target.getPath();
        if (!target.getNamespace().equals(AtomicDawn.MOD_ID) || !path.matches("light_color/[0-9a-f]{1,6}")) {
            return;
        }
        COLORS.put(player.getUUID(), Integer.parseInt(path.substring(12), 16));
    }

    public static void forgetColor(ServerPlayer player) {
        COLORS.remove(player.getUUID());
    }

    public static boolean isOn(ServerPlayer player) {
        return LIT.contains(player.getUUID());
    }

    public static void toggle(ServerPlayer player) {
        if (isOn(player)) {
            turnOff(player);
        } else if (allowed(player)) {
            LIT.add(player.getUUID());
            feedback(player, true);
            sync(player, true);
        }
    }

    public static void turnOff(ServerPlayer player) {
        if (LIT.remove(player.getUUID())) {
            sync(player, false);
            feedback(player, false);
        }
    }

    public static void drop(ServerPlayer player) {
        if (LIT.remove(player.getUUID())) {
            sync(player, false);
        }
    }

    private static boolean allowed(ServerPlayer player) {
        return !player.isSpectator() && (PowerArmorUpgradeEvents.headlamp(player) > 0
            || (AtomicDawn.CONFIG.common.pipboy.general.PIPBOY_ENABLED
                && AtomicDawn.CONFIG.common.pipboy.features.PIPBOY_LIGHT_ENABLED));
    }

    public static void tick(ServerPlayer player) {
        if (!isOn(player)) {
            return;
        }
        if (!allowed(player) || !player.isAlive()) {
            turnOff(player);
        } else if (player.level().getGameTime() % 5 == 0) {
            sync(player, true);
        }
    }

    private static void sync(ServerPlayer player, boolean on) {
        int headlamp = PowerArmorUpgradeEvents.headlamp(player);
        int strength = on
            ? Math.clamp(headlamp > 0 ? headlamp : AtomicDawn.CONFIG.common.pipboy.features.PIPBOY_LIGHT_LEVEL, 1, 15)
            : 0;
        var pos = player.getEyePosition();
        PacketDistributor.sendToPlayersNear(
            player.level(),
            null,
            pos.x,
            pos.y,
            pos.z,
            64D,
            new DynamicLightPayload(
                player.getId(),
                pos,
                strength,
                20,
                headlamp > 0
                    ? PowerArmorUpgradeEvents.headlampColor(player)
                    : COLORS.getOrDefault(player.getUUID(), 0x1AFF80)
            )
        );
    }

    private static void feedback(ServerPlayer player, boolean on) {
        player.level()
            .playSound(
                null,
                player.blockPosition(),
                SoundEvents.UI_BUTTON_CLICK.value(),
                SoundSource.PLAYERS,
                0.4F,
                on ? 1.4F : 1.1F
            );
        player.sendSystemMessage(
            Component.translatable(on ? "pipboy.atomicdawn.light.on" : "pipboy.atomicdawn.light.off"),
            true
        );
    }
}
