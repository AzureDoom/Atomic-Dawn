package mod.azure.atomicdawn.entity.supermutant;

import mod.azure.azurelib.hitbox.AzHitbox;
import mod.azure.azurelib.hitbox.AzHitboxes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

public final class SuiciderShot {

    private SuiciderShot() {}

    public static @Nullable EntityHitResult trace(
        ServerLevel level,
        Vec3 from,
        Vec3 to,
        @Nullable EntityHitResult existing,
        Predicate<Entity> canHit
    ) {
        EntityHitResult best = null;
        double distance = existing == null ? from.distanceToSqr(to) : from.distanceToSqr(existing.getLocation());
        for (
            var mutant : level.getEntitiesOfClass(
                SuperMutantEntity.class,
                new AABB(from, to).inflate(2.0),
                entity -> entity.armedSuicider() && canHit.test(entity)
            )
        ) {
            var hit = AzHitboxes.raycast(mutant, from, to, AzHitbox::blocksProjectiles);
            if (hit.isEmpty() || !hit.get().hitbox().name().equals("suicider_nuke")) {
                continue;
            }
            var location = hit.get().location();
            var candidate = from.distanceToSqr(location);
            if (candidate <= distance || best == null && existing != null && existing.getEntity() == mutant) {
                best = new EntityHitResult(mutant, location);
                distance = candidate;
            }
        }
        return best;
    }
}
