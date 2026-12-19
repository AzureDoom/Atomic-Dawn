package mod.azure.atomicdawn.entity.deathclaw.ai;

import com.azure.azurecortex.api.action.ActionOutcome;
import com.azure.azurecortex.api.blackboard.Blackboard;
import com.azure.azurecortex.runtime.CooldownTracker;
import mod.azure.azurelib.hitbox.AzHitboxRole;
import mod.azure.azurelib.hitbox.AzHitboxes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawAction;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

final class DeathclawLungeTask extends DeathclawTask {

    private static final int ACTIVE_TICKS = 16;

    private static final int MAX_TICKS = 30;

    private static final double MAX_VERTICAL_DELTA = 2.5;

    private static final double AIR_TRAVEL_FACTOR = 5.9;

    private static final double MIN_HORIZONTAL_SPEED = 0.6;

    private static final int MAX_PREDICTION_TICKS = 10;

    private int ticks;

    private boolean contact;

    DeathclawLungeTask() {
        super(60, false);
    }

    static boolean canLunge(DeathclawEntity agent, LivingEntity target) {
        var config = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.lunge;
        if (
            !config.LUNGE_ENABLED || agent.isLegCrippled() || agent.isCrouching() || !agent.onGround() || agent
                .isInWater()
        ) {
            return false;
        }
        var distance = agent.distanceTo(target);
        return distance >= config.LUNGE_MIN_RANGE && distance <= config.LUNGE_MAX_RANGE && Math.abs(
            target.getY() - agent.getY()
        ) < MAX_VERTICAL_DELTA && agent.hasLineOfSight(target);
    }

    @Override
    public void start(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        var config = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.lunge;
        ticks = 0;
        contact = false;
        agent.getNavigation().stop();
        cooldowns.set(DeathclawBrain.LUNGE_COOLDOWN, config.LUNGE_COOLDOWN_TICKS);
        var target = target(blackboard);
        if (target == null) {
            return;
        }
        var predicted = predict(agent, target, config.LUNGE_HORIZONTAL_SPEED);
        var horizontal = new Vec3(predicted.x - agent.getX(), 0, predicted.z - agent.getZ());
        var distance = horizontal.length();
        if (distance < 1.0E-4) {
            horizontal = Vec3.directionFromRotation(0F, agent.getYRot());
            distance = 1.0;
        }
        var speed = Math.clamp(distance / AIR_TRAVEL_FACTOR, MIN_HORIZONTAL_SPEED, config.LUNGE_HORIZONTAL_SPEED);
        var push = horizontal.normalize().scale(speed);
        agent.setDeltaMovement(push.x, config.LUNGE_VERTICAL_SPEED, push.z);
        var yaw = (float) (Mth.atan2(push.z, push.x) * Mth.RAD_TO_DEG) - 90F;
        agent.setYRot(yaw);
        agent.setYBodyRot(yaw);
        agent.setYHeadRot(yaw);
        agent.needsSync = true;
        agent.playAction(DeathclawAction.LUNGE);
        agent.lungeSound();
    }

    private static Vec3 predict(DeathclawEntity agent, LivingEntity target, double maxSpeed) {
        var velocity = new Vec3(target.getX() - target.xo, 0, target.getZ() - target.zo);
        var flight = Math.min(MAX_PREDICTION_TICKS, agent.distanceTo(target) / Math.max(0.1, maxSpeed));
        return target.position().add(velocity.scale(flight));
    }

    @Override
    public ActionOutcome<Void> tick(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        ticks++;
        var target = target(blackboard);
        if (target == null) {
            return ActionOutcome.success();
        }
        if (!contact && ticks <= ACTIVE_TICKS && touching(agent, target)) {
            contact = true;
            if (agent.level() instanceof ServerLevel level && agent.strike(level, target, 1F, 1.0)) {
                agent.setSwipeChained(true);
                cooldowns.set(DeathclawBrain.SWIPE_COOLDOWN, 0);
            }
            return ActionOutcome.success();
        }
        if (ticks > 3 && agent.onGround()) {
            return ActionOutcome.success();
        }
        return ticks >= MAX_TICKS ? ActionOutcome.success() : ActionOutcome.running();
    }

    private static boolean touching(DeathclawEntity agent, LivingEntity target) {
        var area = target.getBoundingBox().inflate(0.15);
        if (AzHitboxes.hasLivePose(agent)) {
            return !AzHitboxes.getIntersecting(agent, area, hitbox -> hitbox.role() == AzHitboxRole.COMBAT).isEmpty();
        }
        return agent.getBoundingBox().inflate(0.4).intersects(area);
    }
}
