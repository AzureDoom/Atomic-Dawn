package mod.azure.atomicdawn.entity.deathclaw.ai;

import com.azure.azurecortex.api.behavior.BehaviorNode;
import com.azure.azurecortex.api.blackboard.Blackboard;
import com.azure.azurecortex.behavior.composite.PrioritySelector;
import com.azure.azurecortex.behavior.decorator.Condition;
import com.azure.azurecortex.behavior.leaf.ActionNode;

import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

final class DeathclawTree {

    private DeathclawTree() {}

    private static boolean hunting(DeathclawEntity agent, Blackboard blackboard) {
        return DeathclawTask.target(blackboard) != null;
    }

    static BehaviorNode<DeathclawEntity, Void> create() {
        var idle = new DeathclawIdleTask();
        var idleVariant = new DeathclawIdleVariantTask();
        var patrol = new DeathclawPatrolTask();
        var chase = new DeathclawChaseTask();
        var lunge = new DeathclawLungeTask();
        var swipe = new DeathclawSwipeTask();
        var stagger = new DeathclawStaggerTask();
        return PrioritySelector.<DeathclawEntity, Void>of(
            new ActionNode<DeathclawEntity, Void>(idle, idle.priority()),
            new Condition<DeathclawEntity, Void>(
                (agent, blackboard, cooldowns) -> !hunting(agent, blackboard)
                    && cooldowns.ready(DeathclawBrain.IDLE_VARIANT_COOLDOWN),
                new ActionNode<DeathclawEntity, Void>(idleVariant, idleVariant.priority())
            ),
            new Condition<DeathclawEntity, Void>(
                (agent, blackboard, cooldowns) -> !hunting(agent, blackboard)
                    && cooldowns.ready(DeathclawBrain.PATROL_COOLDOWN),
                new ActionNode<DeathclawEntity, Void>(patrol, patrol.priority())
            ),
            new Condition<DeathclawEntity, Void>(
                (agent, blackboard, cooldowns) -> hunting(agent, blackboard),
                new ActionNode<DeathclawEntity, Void>(chase, chase.priority())
            ),
            new Condition<DeathclawEntity, Void>(
                (agent, blackboard, cooldowns) -> hunting(agent, blackboard)
                    && cooldowns.ready(DeathclawBrain.LUNGE_COOLDOWN)
                    && DeathclawLungeTask.canLunge(agent, DeathclawTask.target(blackboard)),
                new ActionNode<DeathclawEntity, Void>(lunge, lunge.priority())
            ),
            new Condition<DeathclawEntity, Void>(
                (agent, blackboard, cooldowns) -> hunting(agent, blackboard)
                    && cooldowns.ready(DeathclawBrain.SWIPE_COOLDOWN)
                    && DeathclawSwipeTask.canSwipe(agent, DeathclawTask.target(blackboard)),
                new ActionNode<DeathclawEntity, Void>(swipe, swipe.priority())
            ),
            new Condition<DeathclawEntity, Void>(
                (agent, blackboard, cooldowns) -> agent.staggered(),
                new ActionNode<DeathclawEntity, Void>(stagger, stagger.priority())
            )
        );
    }
}
