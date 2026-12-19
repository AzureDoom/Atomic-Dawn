package mod.azure.atomicdawn.entity.deathclaw.ai;

import com.azure.azurecortex.api.action.ActionOutcome;
import com.azure.azurecortex.api.blackboard.Blackboard;
import com.azure.azurecortex.runtime.CooldownTracker;
import com.azure.azurecortex.runtime.InterruptCategory;

import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

final class DeathclawStaggerTask extends DeathclawTask {

    DeathclawStaggerTask() {
        super(100, false);
    }

    @Override
    public InterruptCategory interruptCategory() {
        return InterruptCategory.EMERGENCY;
    }

    @Override
    public void start(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        agent.getNavigation().stop();
        agent.setSwipeChained(false);
    }

    @Override
    public ActionOutcome<Void> tick(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        return agent.staggered() ? ActionOutcome.running() : ActionOutcome.success();
    }
}
