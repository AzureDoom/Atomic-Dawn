package mod.azure.atomicdawn.legendary;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADEntityUtil;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.registry.ADAttachments;
import mod.azure.atomicdawn.registry.ADSounds;

public final class LegendaryService {

    public static final Identifier HEALTH_MODIFIER = AtomicDawn.id("legendary_health");

    public static final String SCRIPTED_TAG_PREFIX = "atomicdawn_legendary_";

    public static final String NAME_KEY = "entity.atomicdawn.legendary.name";

    private static final DustParticleOptions GREEN = new DustParticleOptions(0x4CFF5A, 1.4F);

    private LegendaryService() {}

    public static boolean enabled() {
        return AtomicDawn.CONFIG.server.legendaryEnemies.general.LEGENDARY_ENEMIES_ENABLED;
    }

    public static LegendaryData data(@Nullable Entity entity) {
        return entity instanceof LivingEntity living && living.hasData(ADAttachments.LEGENDARY.get())
            ? living.getData(ADAttachments.LEGENDARY.get())
            : LegendaryData.NONE;
    }

    public static LegendaryRank rank(@Nullable Entity entity) {
        return data(entity).legendaryRank();
    }

    public static boolean isLegendary(@Nullable Entity entity) {
        return rank(entity).legendary();
    }

    public static boolean managed(LivingEntity entity) {
        return ADEntityUtil.isIn(entity, LegendaryTags.ELIGIBLE) || ADEntityUtil.isIn(entity, LegendaryTags.EVENT_ONLY)
            || ADEntityUtil.isIn(entity, LegendaryTags.ALWAYS_LEGENDARY) || LegendaryProfiles.of(entity)
                .forcesLegendary();
    }

    public static void onFinalizeSpawn(Mob mob, ServerLevelAccessor accessor, EntitySpawnReason reason) {
        if (!(accessor instanceof ServerLevel level) || data(mob).initialized()) {
            return;
        }
        var scripted = scriptedRank(mob);
        if (scripted.isPresent()) {
            assign(mob, scripted.get(), true);
            return;
        }
        if (enabled() && managed(mob)) {
            set(mob, roll(mob, level, reason), true);
        }
    }

    public static void onJoin(Mob mob, ServerLevel level, boolean loadedFromDisk) {
        var data = data(mob);
        if (!data.initialized()) {
            var scripted = scriptedRank(mob);
            if (scripted.isPresent()) {
                assign(mob, scripted.get(), true);
            } else if (enabled() && managed(mob)) {
                set(
                    mob,
                    roll(mob, level, loadedFromDisk ? EntitySpawnReason.CHUNK_GENERATION : EntitySpawnReason.LOAD),
                    true
                );
            } else {
                return;
            }
            data = data(mob);
        } else if (data.rank() > 0) {
            applyAttributes(mob, data.legendaryRank(), false);
        }
        if (data.rank() <= 0) {
            return;
        }
        LegendaryBossBars.track(mob);
        if (!loadedFromDisk) {
            intro(mob, level);
        }
    }

    public static void set(LivingEntity entity, LegendaryRank rank, boolean fillHealth) {
        assign(
            entity,
            LegendaryRank.of(Math.min(rank.stars(), AtomicDawn.CONFIG.server.legendaryEnemies.general.MAX_RANK)),
            fillHealth
        );
    }

    public static void forceRank(LivingEntity entity, LegendaryRank rank) {
        assign(entity, rank, false);
        if (rank.legendary()) {
            LegendaryBossBars.track(entity);
        }
    }

    public static void assign(LivingEntity entity, LegendaryRank rank, boolean fillHealth) {
        entity.setData(ADAttachments.LEGENDARY.get(), data(entity).withRank(rank));
        applyAttributes(entity, rank, fillHealth);
        updateName(entity, rank);
        if (!rank.legendary()) {
            LegendaryBossBars.untrack(entity);
        }
    }

    public static void claimReward(LivingEntity entity) {
        entity.setData(ADAttachments.LEGENDARY.get(), data(entity).claimed());
    }

    public static Optional<LegendaryRank> scriptedRank(Entity entity) {
        for (var tag : entity.entityTags()) {
            if (tag.startsWith(SCRIPTED_TAG_PREFIX)) {
                try {
                    return Optional.of(
                        LegendaryRank.of(
                            Integer.parseInt(tag.substring(SCRIPTED_TAG_PREFIX.length()))
                        )
                    );
                } catch (NumberFormatException ignored) {
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }

    static LegendaryRank roll(Mob mob, ServerLevel level, EntitySpawnReason reason) {
        var profile = LegendaryProfiles.of(mob);
        var maxRank = Math.min(AtomicDawn.CONFIG.server.legendaryEnemies.general.MAX_RANK, profile.maxRank());
        if (profile.fixedRank().isPresent()) {
            return LegendaryRank.of(Math.min(profile.fixedRank().get(), maxRank));
        }
        if (ADEntityUtil.isIn(mob, LegendaryTags.EXCLUDED) || maxRank <= 0) {
            return LegendaryRank.NONE;
        }
        var always = ADEntityUtil.isIn(mob, LegendaryTags.ALWAYS_LEGENDARY);
        var guaranteed = profile.guaranteedRanks().getOrDefault(reason.name().toLowerCase(Locale.ROOT), 0);
        var minRank = Math.max(profile.minRank(), always ? 1 : 0);
        var floor = Math.clamp(guaranteed, Math.min(minRank, maxRank), maxRank);
        var natural = natural(reason);
        var cap = maxRank;
        var spawning = AtomicDawn.CONFIG.server.legendaryEnemies.spawning;
        if (natural) {
            cap = Math.min(cap, spawning.MAX_NATURAL_RANK);
            if (!spawning.FOUR_STAR_NATURAL_SPAWNS) {
                cap = Math.min(cap, 3);
            }
        }
        if (!ADEntityUtil.isIn(mob, LegendaryTags.FOUR_STAR_ELIGIBLE)) {
            cap = Math.min(cap, 3);
        }
        cap = Math.max(cap, floor);
        if (floor > 0 || (cap > 0 && mob.getRandom().nextDouble() < chance(mob, level, reason, profile))) {
            return LegendaryRank.weighted(mob.getRandom(), Math.max(1, floor), cap);
        }
        return LegendaryRank.NONE;
    }

    private static boolean natural(EntitySpawnReason reason) {
        return reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION
            || reason == EntitySpawnReason.PATROL;
    }

    private static double chance(Mob mob, ServerLevel level, EntitySpawnReason reason, LegendaryProfile profile) {
        var spawning = AtomicDawn.CONFIG.server.legendaryEnemies.spawning;
        var eligible = ADEntityUtil.isIn(mob, LegendaryTags.ELIGIBLE);
        var eventOnly = ADEntityUtil.isIn(mob, LegendaryTags.EVENT_ONLY);
        var base = spawning.LEGENDARY_SPAWN_CHANCE * profile.spawnChanceMultiplier();
        var chance = switch (reason) {
            case NATURAL, CHUNK_GENERATION, PATROL -> eligible ? base : 0.0;
            case STRUCTURE, EVENT -> eligible || eventOnly ? base * spawning.ENCOUNTER_MULTIPLIER : 0.0;
            case SPAWNER, TRIAL_SPAWNER -> eligible && spawning.ALLOW_SPAWNER_SPAWNS ? base : 0.0;
            case MOB_SUMMONED -> eligible && spawning.ALLOW_SUMMONED_SPAWNS ? base : 0.0;
            default -> 0.0;
        };
        if (chance <= 0.0) {
            return 0.0;
        }
        var pos = mob.blockPosition();
        if (natural(reason) && ADWorldgenUtil.biomeIs(level, pos, LegendaryTags.NO_NATURAL)) {
            return 0.0;
        }
        if (ADWorldgenUtil.biomeIs(level, pos, LegendaryTags.HIGH_THREAT)) {
            chance *= spawning.HIGH_THREAT_MULTIPLIER;
        }
        return Math.min(1.0, chance);
    }

    public static void applyAttributes(LivingEntity entity, LegendaryRank rank, boolean fillHealth) {
        var attribute = entity.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null) {
            return;
        }
        var amount = rank.healthMultiplier() - 1.0;
        var existing = attribute.getModifier(HEALTH_MODIFIER);
        var wanted = rank.legendary() && amount > 0.0;
        var unchanged = wanted ? existing != null && existing.amount() == amount : existing == null;
        if (unchanged && !fillHealth) {
            return;
        }
        var oldMax = entity.getMaxHealth();
        var ratio = oldMax > 0F ? entity.getHealth() / oldMax : 1F;
        if (!unchanged) {
            attribute.removeModifier(HEALTH_MODIFIER);
            if (wanted) {
                attribute.addPermanentModifier(
                    new AttributeModifier(HEALTH_MODIFIER, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
                );
            }
        }
        if (entity.isDeadOrDying()) {
            return;
        }
        var max = entity.getMaxHealth();
        entity.setHealth(fillHealth ? max : Math.clamp(ratio * max, Math.min(1F, max), max));
    }

    private static void updateName(LivingEntity entity, LegendaryRank rank) {
        var current = entity.getCustomName();
        var ours = current != null && current.getContents() instanceof TranslatableContents contents && NAME_KEY
            .equals(contents.getKey());
        if (!rank.legendary()) {
            if (ours) {
                entity.setCustomName(original(entity, current));
            }
            return;
        }
        var base = ours ? original(entity, current) : current;
        entity.setCustomName(
            Component.translatable(
                NAME_KEY,
                base != null ? base : entity.getType().getDescription(),
                rank.starsComponent()
            )
        );
    }

    @Nullable
    private static Component original(LivingEntity entity, Component legendaryName) {
        if (
            legendaryName.getContents() instanceof TranslatableContents contents && contents.getArgs().length > 0
                && contents.getArgs()[0] instanceof Component name && !name.equals(entity.getType().getDescription())
        ) {
            return name;
        }
        return null;
    }

    private static void intro(LivingEntity entity, ServerLevel level) {
        level.sendParticles(
            GREEN,
            entity.getX(),
            entity.getY() + entity.getBbHeight() * 0.5,
            entity.getZ(),
            40,
            entity.getBbWidth() * 0.6,
            entity.getBbHeight() * 0.5,
            entity.getBbWidth() * 0.6,
            0.02
        );
        level.sendParticles(
            ParticleTypes.HAPPY_VILLAGER,
            entity.getX(),
            entity.getY() + entity.getBbHeight() * 0.5,
            entity.getZ(),
            16,
            entity.getBbWidth() * 0.6,
            entity.getBbHeight() * 0.5,
            entity.getBbWidth() * 0.6,
            0.0
        );
        level.playSound(
            null,
            entity.getX(),
            entity.getY(),
            entity.getZ(),
            ADSounds.LEGENDARY_ACTIVATE.get(),
            SoundSource.HOSTILE,
            1F,
            1F
        );
    }
}
