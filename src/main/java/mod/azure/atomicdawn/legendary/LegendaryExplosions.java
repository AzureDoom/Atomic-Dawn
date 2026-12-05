package mod.azure.atomicdawn.legendary;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.ArrayList;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.radiation.FalloutCloudEntity;
import mod.azure.atomicdawn.registry.ADAttachments;

public final class LegendaryExplosions {

    private LegendaryExplosions() {}

    public static void schedule(ServerLevel level, LivingEntity entity) {
        var delay = AtomicDawn.CONFIG.server.legendaryEnemies.abilities.EXPLOSION_DELAY_TICKS;
        var entry = new PendingExplosions.Entry(
            entity.position(),
            level.getGameTime() + delay,
            LegendaryService.rank(entity).stars()
        );
        level.setData(ADAttachments.LEGENDARY_EXPLOSIONS.get(), pending(level).with(entry));
        level.playSound(
            null,
            entity.getX(),
            entity.getY(),
            entity.getZ(),
            SoundEvents.TNT_PRIMED,
            SoundSource.HOSTILE,
            1F,
            0.8F
        );
    }

    private static PendingExplosions pending(ServerLevel level) {
        return level.hasData(ADAttachments.LEGENDARY_EXPLOSIONS.get())
            ? level.getData(ADAttachments.LEGENDARY_EXPLOSIONS.get())
            : PendingExplosions.EMPTY;
    }

    public static void tick(ServerLevel level) {
        if (!level.hasData(ADAttachments.LEGENDARY_EXPLOSIONS.get())) {
            return;
        }
        var current = pending(level);
        if (current.entries().isEmpty()) {
            return;
        }
        var now = level.getGameTime();
        var remaining = new ArrayList<PendingExplosions.Entry>();
        var due = new ArrayList<PendingExplosions.Entry>();
        for (var entry : current.entries()) {
            (now >= entry.detonateAt() ? due : remaining).add(entry);
        }
        if (now % 20 == 0) {
            for (var entry : remaining) {
                var position = entry.position();
                if (level.isLoaded(BlockPos.containing(position))) {
                    level.sendParticles(
                        ParticleTypes.SMOKE,
                        position.x,
                        position.y + 0.5,
                        position.z,
                        6,
                        0.3,
                        0.3,
                        0.3,
                        0.01
                    );
                }
            }
        }
        if (due.isEmpty()) {
            return;
        }
        level.setData(ADAttachments.LEGENDARY_EXPLOSIONS.get(), new PendingExplosions(remaining));
        for (var entry : due) {
            detonate(level, entry);
        }
    }

    private static void detonate(ServerLevel level, PendingExplosions.Entry entry) {
        var position = entry.position();
        if (!level.isLoaded(BlockPos.containing(position))) {
            return;
        }
        var config = AtomicDawn.CONFIG.server.legendaryEnemies.abilities;
        level.explode(
            null,
            position.x,
            position.y,
            position.z,
            (float) config.EXPLOSION_POWER,
            Level.ExplosionInteraction.NONE
        );
        if (config.HAZARD_TICKS > 0) {
            var cloud = FalloutCloudEntity.create(
                level,
                position.x,
                position.y + 0.5,
                position.z,
                2.5F + entry.rank() * 0.5F,
                config.HAZARD_TICKS
            );
            level.addFreshEntity(cloud);
        }
    }
}
