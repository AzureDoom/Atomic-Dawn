package mod.azure.atomicdawn.weapon.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.entity.ExplosiveProjectileEntity;
import mod.azure.atomicdawn.registry.ADEntities;
import mod.azure.atomicdawn.weapon.definition.WeaponDefinition;

public final class ProjectileLauncher {

    private ProjectileLauncher() {}

    public record PendingLaunch(
        ServerLevel level,
        long releaseTick,
        ItemStack weapon,
        WeaponDefinition definition,
        float damageMultiplier,
        @Nullable Vec3 shotDirection,
        @Nullable Vec3 aimAt
    ) {

        public void release(ServerPlayer shooter) {
            var muzzle = Muzzle.position(shooter);
            var look = shooter.getViewVector(1F);
            var right = look.cross(new Vec3(0, 1, 0));
            var up = right.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : right.normalize().cross(look);
            var center = muzzle.add(look.scale(0.6441)).add(up.scale(0.28));
            var start = center.add(0, -0.25, 0);
            var eye = shooter.getEyePosition();
            var block = level.clip(
                new ClipContext(eye, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter)
            );
            var end = block.getType() == HitResult.Type.MISS ? center : block.getLocation();
            var entity = ProjectileUtil.getEntityHitResult(
                shooter,
                eye,
                end,
                shooter.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0),
                target -> target != shooter && target.isPickable() && !target.isSpectator()
                    && target.getRootVehicle() != shooter.getRootVehicle(),
                eye.distanceToSqr(end)
            );
            HitResult impact = entity != null ? entity : block;
            if (impact.getType() != HitResult.Type.MISS) {
                start = impact.getLocation().add(0, -0.25, 0);
            }
            var direction = aimAt != null ? aimAt.subtract(center).normalize() : shotDirection;
            if (direction == null || direction.lengthSqr() < 1.0E-6) {
                direction = look;
            }
            var projectile = spawn(level, shooter, weapon, definition, damageMultiplier, direction, start);
            if (impact.getType() != HitResult.Type.MISS) {
                projectile.onHit(impact);
            }
        }
    }

    public static void launch(
        ServerLevel level,
        ServerPlayer shooter,
        ItemStack weapon,
        WeaponDefinition definition,
        float damageMultiplier,
        float coneDeg,
        @Nullable Vec3 aimAt
    ) {
        var muzzle = Muzzle.position(shooter);
        var direction = aimAt != null
            ? aimAt.subtract(muzzle).normalize()
            : SpreadModel.randomDirection(shooter.getViewVector(1F), coneDeg, shooter.getRandom());
        spawn(level, shooter, weapon, definition, damageMultiplier, direction, muzzle.add(0, -0.25, 0));
    }

    private static ExplosiveProjectileEntity spawn(
        ServerLevel level,
        ServerPlayer shooter,
        ItemStack weapon,
        WeaponDefinition definition,
        float damageMultiplier,
        Vec3 direction,
        Vec3 start
    ) {
        var parameters = definition.projectile().orElseThrow();
        var projectile = new ExplosiveProjectileEntity(ADEntities.MINI_NUKE.get(), level);
        projectile.setOwner(shooter);
        projectile.setPos(start.x, start.y, start.z);
        projectile.configure(weapon, definition, parameters, definition.damage().base() * damageMultiplier);
        projectile.setDeltaMovement(direction.scale(parameters.speed()));
        projectile.setYRot((float) (Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG));
        projectile.setXRot((float) (Mth.atan2(-direction.y, direction.horizontalDistance()) * Mth.RAD_TO_DEG));
        projectile.yRotO = projectile.getYRot();
        projectile.xRotO = projectile.getXRot();
        level.addFreshEntity(projectile);
        return projectile;
    }
}
