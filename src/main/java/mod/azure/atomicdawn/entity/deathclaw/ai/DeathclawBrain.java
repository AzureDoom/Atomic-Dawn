package mod.azure.atomicdawn.entity.deathclaw.ai;

import com.azure.azurecortex.api.blackboard.CommonBlackboardKeys;
import com.azure.azurecortex.runtime.CortexRuntime;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;
import mod.azure.atomicdawn.helper.ADEntityUtil;
import mod.azure.atomicdawn.npc.NpcEntity;

public final class DeathclawBrain {

    public static final TagKey<EntityType<?>> TARGETS = TagKey.create(
        Registries.ENTITY_TYPE,
        AtomicDawn.id("deathclaw_targets")
    );

    public static final String SWIPE_COOLDOWN = "atomicdawn:deathclaw/swipe";

    public static final String LUNGE_COOLDOWN = "atomicdawn:deathclaw/lunge";

    public static final String PATROL_COOLDOWN = "atomicdawn:deathclaw/patrol";

    public static final String IDLE_VARIANT_COOLDOWN = "atomicdawn:deathclaw/idle_variant";

    private static final int MIN_SCAN_INTERVAL = 5;

    private static final int MAX_SCAN_INTERVAL = 10;

    private static final int LOSE_SIGHT_TICKS = 200;

    private final DeathclawEntity claw;

    private final CortexRuntime<DeathclawEntity, Void> runtime;

    private long lastSeenTick;

    @Nullable
    private LivingEntity provoker;

    private long nextScanTick;

    public DeathclawBrain(DeathclawEntity claw) {
        this.claw = claw;
        this.runtime = new CortexRuntime<>(claw, null, DeathclawTree.create());
        runtime.getCooldowns().set(IDLE_VARIANT_COOLDOWN, 60 + claw.getRandom().nextInt(120));
    }

    public void tick() {
        sense(claw.level().getGameTime());
        runtime.tick();
    }

    public boolean provoke(LivingEntity attacker) {
        if (!validTarget(claw, attacker) && !retaliable(attacker)) {
            return false;
        }
        provoker = attacker;
        return true;
    }

    private boolean engageable(LivingEntity candidate) {
        return validTarget(claw, candidate) || candidate == provoker && retaliable(candidate);
    }

    private boolean retaliable(LivingEntity attacker) {
        return ADEntityUtil.canRetaliate(claw, attacker);
    }

    private void sense(long now) {
        if (provoker != null && provoker != target()) {
            provoker = null;
        }
        var blackboard = runtime.getBlackboard();
        var target = target();
        if (target == null && blackboard.has(CommonBlackboardKeys.TARGET)) {
            blackboard.remove(CommonBlackboardKeys.TARGET);
        } else if (target != null && !engageable(target)) {
            blackboard.remove(CommonBlackboardKeys.TARGET);
            target = null;
        }
        if (target != null) {
            if (canSense(target)) {
                lastSeenTick = now;
            } else if (now - lastSeenTick > LOSE_SIGHT_TICKS) {
                blackboard.remove(CommonBlackboardKeys.TARGET);
                target = null;
            }
        }
        if (now < nextScanTick) {
            return;
        }
        nextScanTick = now + MIN_SCAN_INTERVAL + claw.getRandom().nextInt(MAX_SCAN_INTERVAL - MIN_SCAN_INTERVAL + 1);
        if (target != null && canSense(target)) {
            return;
        }
        var found = scan();
        if (found != null && found != target) {
            setTarget(found);
            if (target == null) {
                claw.alertPack(found);
            }
        }
    }

    private boolean canSense(LivingEntity candidate) {
        var config = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.senses;
        var distanceSqr = claw.distanceToSqr(candidate);
        if (distanceSqr <= config.PROXIMITY_RANGE * config.PROXIMITY_RANGE) {
            return true;
        }
        if (distanceSqr > config.DETECTION_RANGE * config.DETECTION_RANGE) {
            return false;
        }
        return inVisionCone(candidate, config.VISION_CONE_DEGREES) && claw.getSensing().hasLineOfSight(candidate);
    }

    private boolean inVisionCone(LivingEntity candidate, double coneDegrees) {
        if (coneDegrees >= 360.0) {
            return true;
        }
        var dx = candidate.getX() - claw.getX();
        var dz = candidate.getZ() - claw.getZ();
        var length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4) {
            return true;
        }
        var yaw = claw.getYHeadRot() * Mth.DEG_TO_RAD;
        var lookX = -Mth.sin(yaw);
        var lookZ = Mth.cos(yaw);
        var dot = (dx * lookX + dz * lookZ) / length;
        return dot >= Math.cos(Math.toRadians(coneDegrees * 0.5));
    }

    @Nullable
    private LivingEntity scan() {
        var range = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.senses.DETECTION_RANGE;
        return claw.level()
            .getEntitiesOfClass(
                LivingEntity.class,
                claw.getBoundingBox().inflate(range),
                candidate -> candidate != claw && validTarget(claw, candidate) && canSense(candidate)
            )
            .stream()
            .min(Comparator.comparingDouble(claw::distanceToSqr))
            .orElse(null);
    }

    @Nullable
    public LivingEntity target() {
        LivingEntity target = runtime.getBlackboard().get(CommonBlackboardKeys.TARGET);
        return target != null && target.isAlive() ? target : null;
    }

    public void setTarget(LivingEntity target) {
        runtime.getBlackboard().set(CommonBlackboardKeys.TARGET, target);
        lastSeenTick = claw.level().getGameTime();
    }

    public static boolean validTarget(DeathclawEntity claw, LivingEntity candidate) {
        if (!candidate.isAlive() || candidate instanceof DeathclawEntity || candidate.isInvulnerable()) {
            return false;
        }
        if (candidate instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        if (candidate instanceof NpcEntity npc) {
            return npc.canFight();
        }
        if (candidate instanceof AbstractVillager) {
            return AtomicDawn.CONFIG.server.entities.creatures.deathclaws.senses.ATTACK_VILLAGERS;
        }
        return ADEntityUtil.isIn(candidate, TARGETS);
    }
}
