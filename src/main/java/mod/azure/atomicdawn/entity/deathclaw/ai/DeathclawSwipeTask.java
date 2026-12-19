package mod.azure.atomicdawn.entity.deathclaw.ai;

import com.azure.azurecortex.api.action.ActionOutcome;
import com.azure.azurecortex.api.blackboard.Blackboard;
import com.azure.azurecortex.runtime.CooldownTracker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawAction;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

final class DeathclawSwipeTask extends DeathclawTask {

    private static final int HIT_TICK = 5;

    private static final int COMBO_SECOND_HIT_TICK = 17;

    private static final double STRIKE_SLACK = 0.4;

    private static final double CHAIN_SLACK = 0.6;

    private static final float BITE_MULTIPLIER = 1.15F;

    private DeathclawAction attack = DeathclawAction.SWIPE_LEFT;

    private boolean left;

    private int ticks;

    DeathclawSwipeTask() {
        super(70, false);
    }

    static boolean canSwipe(DeathclawEntity agent, LivingEntity target) {
        return agent.inSwipeRange(target, 0.0) || agent.swipeChained() && agent.inSwipeRange(target, CHAIN_SLACK);
    }

    @Override
    public void start(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        var config = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.combat;
        var chained = agent.swipeChained();
        agent.setSwipeChained(false);
        ticks = 0;
        left = !left;
        var roll = agent.getRandom().nextDouble();
        if (!chained && roll < config.COMBO_CHANCE) {
            attack = DeathclawAction.COMBO;
        } else if (!chained && roll < config.COMBO_CHANCE + config.BITE_CHANCE) {
            attack = DeathclawAction.BITE;
        } else {
            attack = left ? DeathclawAction.SWIPE_LEFT : DeathclawAction.SWIPE_RIGHT;
        }
        cooldowns.set(DeathclawBrain.SWIPE_COOLDOWN, Math.max(agent.swipeCooldown(), attack.duration()));
        agent.getNavigation().stop();
        var target = target(blackboard);
        if (target != null) {
            agent.faceTarget(target);
        }
        agent.playAction(attack);
        agent.attackSound();
    }

    @Override
    public ActionOutcome<Void> tick(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        ticks++;
        var target = target(blackboard);
        if (target != null) {
            agent.faceTarget(target);
            if (ticks == HIT_TICK || attack == DeathclawAction.COMBO && ticks == COMBO_SECOND_HIT_TICK) {
                hit(agent, target);
            }
        }
        return ticks >= attack.duration() ? ActionOutcome.success() : ActionOutcome.running();
    }

    private void hit(DeathclawEntity agent, LivingEntity target) {
        if (!(agent.level() instanceof ServerLevel level) || !agent.inSwipeRange(target, STRIKE_SLACK)) {
            return;
        }
        var config = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.combat;
        var multiplier = attack == DeathclawAction.BITE ? BITE_MULTIPLIER : 1F;
        agent.strike(level, target, multiplier, config.ARMOR_PIERCE_FRACTION);
    }
}
