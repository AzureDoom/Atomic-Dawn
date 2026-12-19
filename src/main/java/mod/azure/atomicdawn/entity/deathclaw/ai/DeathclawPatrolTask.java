package mod.azure.atomicdawn.entity.deathclaw.ai;

import com.azure.azurecortex.api.action.ActionOutcome;
import com.azure.azurecortex.api.action.ActionStatus;
import com.azure.azurecortex.api.blackboard.Blackboard;
import com.azure.azurecortex.runtime.CooldownTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

final class DeathclawPatrolTask extends DeathclawTask {

    private static final int MAX_TICKS = 240;

    private static final double ARRIVAL_RADIUS = 2.0;

    private final DeathclawPathing pathing = new DeathclawPathing();

    @Nullable
    private BlockPos destination;

    private int ticks;

    DeathclawPatrolTask() {
        super(10, true);
    }

    @Override
    public void start(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        ticks = 0;
        pathing.reset();
        destination = pick(agent);
    }

    @Nullable
    private static BlockPos pick(DeathclawEntity agent) {
        var radius = AtomicDawn.CONFIG.server.entities.creatures.deathclaws.behavior.PATROL_RADIUS;
        var home = agent.home();
        Vec3 spot;
        if (agent.blockPosition().distSqr(home) > (double) radius * radius) {
            spot = DefaultRandomPos.getPosTowards(agent, 10, 7, Vec3.atBottomCenterOf(home), Math.PI / 2);
        } else {
            spot = DefaultRandomPos.getPos(agent, Math.min(radius, 12), 6);
        }
        return spot == null ? null : BlockPos.containing(spot);
    }

    @Override
    public ActionOutcome<Void> tick(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns) {
        ticks++;
        if (destination == null || ticks >= MAX_TICKS || pathing.arrived(agent, destination, ARRIVAL_RADIUS)) {
            return ActionOutcome.success();
        }
        if (!agent.staggered()) {
            pathing.follow(agent, destination, agent.patrolSpeed());
        }
        return ActionOutcome.running();
    }

    @Override
    public void stop(DeathclawEntity agent, Blackboard blackboard, CooldownTracker cooldowns, ActionStatus reason) {
        agent.getNavigation().stop();
        pathing.reset();
        destination = null;
        cooldowns.set(DeathclawBrain.PATROL_COOLDOWN, 60 + agent.getRandom().nextInt(100));
    }
}
