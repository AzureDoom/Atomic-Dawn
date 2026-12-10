package mod.azure.atomicdawn.entity.supermutant.ai;

import com.azure.azurecortex.api.action.ActionOutcome;
import com.azure.azurecortex.api.action.ActionStatus;
import com.azure.azurecortex.api.blackboard.Blackboard;
import com.azure.azurecortex.runtime.CooldownTracker;
import net.minecraft.server.level.ServerLevel;

import mod.azure.atomicdawn.entity.supermutant.SuperMutantAction;
import mod.azure.atomicdawn.entity.supermutant.SuperMutantCombatState;
import mod.azure.atomicdawn.entity.supermutant.SuperMutantEntity;
import mod.azure.atomicdawn.entity.supermutant.SuperMutantStance;
import mod.azure.atomicdawn.registry.ADDamageTypes;

final class SuperMutantSuiciderTask extends SuperMutantTask {

    private int ticks;

    SuperMutantSuiciderTask() {
        super(120, true);
    }

    @Override
    public void start(SuperMutantEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        ticks = 0;
        agent.playAction(SuperMutantAction.STOP);
        agent.setStance(SuperMutantStance.SUICIDER);
        state(blackboard, SuperMutantCombatState.MELEE);
    }

    @Override
    public ActionOutcome<Void> tick(SuperMutantEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        var target = target(blackboard);
        if (target == null || !agent.isAlive()) {
            return ActionOutcome.success();
        }
        if (visible(blackboard) && agent.inReach(target, 0.3) && agent.level() instanceof ServerLevel level) {
            agent.detonate(level, ADDamageTypes.source(level, ADDamageTypes.NUCLEAR, agent));
            return ActionOutcome.success();
        }
        if (ticks++ % 5 == 0) {
            if (visible(blackboard)) {
                agent.getLookControl().setLookAt(target, 30F, 30F);
                agent.getNavigation().moveTo(target, 1.65);
            } else {
                var last = blackboard.get(SuperMutantBlackboardKeys.LAST_KNOWN_POS);
                if (last != null) {
                    agent.getNavigation().moveTo(last.getX() + 0.5, last.getY(), last.getZ() + 0.5, 1.65);
                }
            }
        }
        return ActionOutcome.running();
    }

    @Override
    public void stop(SuperMutantEntity agent, Blackboard blackboard, CooldownTracker cooldowns, ActionStatus reason) {
        agent.getNavigation().stop();
    }
}
