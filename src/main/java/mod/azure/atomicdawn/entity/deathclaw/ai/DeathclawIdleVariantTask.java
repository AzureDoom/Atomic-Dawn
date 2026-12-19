package mod.azure.atomicdawn.entity.deathclaw.ai;

import com.azure.azurecortex.api.action.ActionOutcome;
import com.azure.azurecortex.api.action.ActionStatus;
import com.azure.azurecortex.api.blackboard.Blackboard;
import com.azure.azurecortex.runtime.CooldownTracker;

import mod.azure.atomicdawn.entity.deathclaw.DeathclawAction;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

final class DeathclawIdleVariantTask extends DeathclawTask {

    private DeathclawAction variant = DeathclawAction.IDLE_SNIFF;

    private int ticks;

    DeathclawIdleVariantTask() {
        super(15, true);
    }

    @Override
    public void start(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        ticks = 0;
        agent.getNavigation().stop();
        variant = DeathclawAction.randomIdle(agent.getRandom());
        agent.playAction(variant);
    }

    @Override
    public ActionOutcome<Void> tick(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        ticks++;
        if (ticks == soundTick(variant)) {
            switch (variant) {
                case IDLE_SCRAPE, IDLE_CLAW_FLEX -> agent.scrapeSound();
                case IDLE_ROAR -> agent.growlSound();
                default -> {}
            }
        }
        return ticks >= variant.duration() ? ActionOutcome.success() : ActionOutcome.running();
    }

    private static int soundTick(DeathclawAction variant) {
        return switch (variant) {
            case IDLE_SCRAPE -> 18;
            case IDLE_CLAW_FLEX -> 12;
            case IDLE_ROAR -> 6;
            default -> -1;
        };
    }

    @Override
    public void stop(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns, ActionStatus reason) {
        if (reason == ActionStatus.INTERRUPTED && agent.currentAction() == variant) {
            agent.playAction(DeathclawAction.NONE);
        }
        cooldowns.set(DeathclawBrain.IDLE_VARIANT_COOLDOWN, 120 + agent.getRandom().nextInt(200));
    }
}
