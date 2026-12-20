package mod.azure.atomicdawn.entity.deathclaw.ai;

import com.azure.azurecortex.api.action.ActionOutcome;
import com.azure.azurecortex.api.action.ActionStatus;
import com.azure.azurecortex.api.blackboard.Blackboard;
import com.azure.azurecortex.runtime.CooldownTracker;

import mod.azure.atomicdawn.entity.deathclaw.DeathclawAction;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

final class DeathclawChaseTask extends DeathclawTask {

    private static final double DIRECT_RANGE = 2.5;

    private static final int DIRECT_REPATH_TICKS = 4;

    private final DeathclawPathing pathing = new DeathclawPathing();

    private int ticks;

    DeathclawChaseTask() {
        super(40, true);
    }

    @Override
    public void start(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        ticks = 0;
        pathing.reset();
        agent.setSwipeChained(false);
        if (agent.currentAction().idle()) {
            agent.playAction(DeathclawAction.NONE);
        }
    }

    @Override
    public ActionOutcome<Void> tick(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        var target = target(blackboard);
        if (target == null) {
            return ActionOutcome.success();
        }
        ticks++;
        agent.getLookControl().setLookAt(target, 30F, 30F);
        if (agent.staggered()) {
            return ActionOutcome.running();
        }
        agent.breachTowards(target);
        var speed = agent.chaseSpeed();
        if (
            agent.distanceTo(target) <= DIRECT_RANGE && agent.hasLineOfSight(target) && agent.hasClearRun(
                target.position()
            )
        ) {
            if (agent.isCrouching()) {
                DeathclawPathing.steer(agent, target.position(), speed);
            } else if (ticks % DIRECT_REPATH_TICKS == 0) {
                agent.getNavigation().moveTo(target, speed);
            }
            return ActionOutcome.running();
        }
        pathing.follow(agent, target.blockPosition(), speed);
        return ActionOutcome.running();
    }

    @Override
    public void stop(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns, ActionStatus reason) {
        agent.getNavigation().stop();
        pathing.reset();
    }
}
