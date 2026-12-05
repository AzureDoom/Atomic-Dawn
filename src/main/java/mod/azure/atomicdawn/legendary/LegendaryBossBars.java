package mod.azure.atomicdawn.legendary;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADEntityUtil;

public final class LegendaryBossBars {

    private static final int INTERVAL = 5;

    private static final Map<UUID, Tracked> TRACKED = new HashMap<>();

    private record Tracked(
        WeakReference<LivingEntity> entity,
        ServerBossEvent bar
    ) {}

    private LegendaryBossBars() {}

    public static boolean shows(LivingEntity entity) {
        if (!AtomicDawn.CONFIG.server.legendaryEnemies.general.BOSS_BARS || !LegendaryService.isLegendary(entity)) {
            return false;
        }
        return ADEntityUtil.isIn(entity, LegendaryTags.BOSS_BAR) || ADEntityUtil.isIn(
            entity,
            LegendaryTags.ALWAYS_LEGENDARY
        ) || LegendaryProfiles.of(entity).bossBar();
    }

    public static void track(LivingEntity entity) {
        if (entity.level().isClientSide()) {
            return;
        }
        if (!shows(entity)) {
            untrack(entity);
            return;
        }
        var existing = TRACKED.get(entity.getUUID());
        if (existing != null && existing.entity().get() == entity) {
            return;
        }
        untrack(entity);
        var bar = new ServerBossEvent(
            Mth.createInsecureUUID(entity.getRandom()),
            entity.getDisplayName(),
            BossEvent.BossBarColor.YELLOW,
            BossEvent.BossBarOverlay.NOTCHED_10
        );
        TRACKED.put(entity.getUUID(), new Tracked(new WeakReference<>(entity), bar));
    }

    public static void untrack(Entity entity) {
        var tracked = TRACKED.remove(entity.getUUID());
        if (tracked != null) {
            tracked.bar().removeAllPlayers();
        }
    }

    public static void tick(MinecraftServer server) {
        if (TRACKED.isEmpty() || server.getTickCount() % INTERVAL != 0) {
            return;
        }
        var range = AtomicDawn.CONFIG.server.legendaryEnemies.general.BOSS_BAR_RANGE;
        var rangeSqr = (double) range * range;
        var iterator = TRACKED.values().iterator();
        while (iterator.hasNext()) {
            var tracked = iterator.next();
            var entity = tracked.entity().get();
            var bar = tracked.bar();
            if (
                entity == null || entity.isRemoved() || !entity.isAlive() || !(entity
                    .level() instanceof ServerLevel level) || !shows(entity)
            ) {
                bar.removeAllPlayers();
                iterator.remove();
                continue;
            }
            bar.setName(entity.getDisplayName());
            bar.setProgress(Math.clamp(entity.getHealth() / Math.max(1F, entity.getMaxHealth()), 0F, 1F));
            for (var player : level.players()) {
                if (!player.isSpectator() && player.distanceToSqr(entity) <= rangeSqr) {
                    bar.addPlayer(player);
                } else {
                    bar.removePlayer(player);
                }
            }
            for (var player : List.copyOf(bar.getPlayers())) {
                if (player.isRemoved() || player.level() != level) {
                    bar.removePlayer(player);
                }
            }
        }
    }

    public static void clear() {
        for (var tracked : TRACKED.values()) {
            tracked.bar().removeAllPlayers();
        }
        TRACKED.clear();
    }
}
