package mod.azure.atomicdawn.weapon.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import mod.azure.atomicdawn.network.LaserBeamPayload;
import mod.azure.atomicdawn.weapon.definition.WeaponDefinition;

public final class LaserBeams {

    private LaserBeams() {}

    public static void send(
        ServerLevel level,
        LivingEntity shooter,
        Vec3 start,
        Vec3 end,
        WeaponDefinition.Tracer tracer
    ) {
        if (start.distanceToSqr(end) < 0.0001) {
            return;
        }
        LaserBeamLight.flash(level, start, end);
        var center = start.lerp(end, 0.5);
        PacketDistributor.sendToPlayersNear(
            level,
            null,
            center.x,
            center.y,
            center.z,
            64D + start.distanceTo(end) * 0.5D,
            new LaserBeamPayload(shooter.getId(), start, end, tracer.color(), tracer.size())
        );
    }
}
