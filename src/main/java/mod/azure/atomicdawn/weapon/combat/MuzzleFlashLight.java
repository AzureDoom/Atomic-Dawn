package mod.azure.atomicdawn.weapon.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import mod.azure.atomicdawn.network.DynamicLightPayload;

public final class MuzzleFlashLight {

    private MuzzleFlashLight() {}

    public static void flash(ServerLevel level, ServerPlayer shooter) {
        flash(level, Muzzle.position(shooter));
    }

    public static void flash(ServerLevel level, Vec3 position) {
        PacketDistributor.sendToPlayersNear(
            level,
            null,
            position.x,
            position.y,
            position.z,
            64D,
            new DynamicLightPayload(-1, position, 15, 4, 0xFFF080)
        );
    }
}
