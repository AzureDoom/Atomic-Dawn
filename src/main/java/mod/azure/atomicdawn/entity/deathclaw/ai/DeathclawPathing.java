package mod.azure.atomicdawn.entity.deathclaw.ai;

import com.azure.azurecortex.config.CortexConfig;
import com.azure.azurecortex.navigation.astar.IncrementalPathSession;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

final class DeathclawPathing {

    private static final int MAX_RANGE = 64;

    private static final int MAX_SEARCHED = 4000;

    private static final int GOAL_RADIUS = 1;

    private static final int REPATH_TICKS = 20;

    private static final int MIN_REPATH_TICKS = 5;

    private static final double REPATH_DISTANCE_SQR = 4.0;

    private static final double REACHED_SQR = 1.5 * 1.5;

    private static final double CROUCHED_REACHED_SQR = 0.45 * 0.45;

    private static final int STUCK_TICKS = 40;

    private static final double STUCK_DISTANCE_SQR = 0.5 * 0.5;

    private static final int LOOKAHEAD = 3;

    private static final int REISSUE_TICKS = 5;

    @Nullable
    private IncrementalPathSession session;

    private List<BlockPos> path = List.of();

    @Nullable
    private BlockPos goal;

    private int index;

    private int issued = -1;

    private int ticks;

    private int lastRepath;

    private int lastIssue;

    private int lastProgress;

    @Nullable
    private Vec3 progressPos;

    void reset() {
        session = null;
        path = List.of();
        goal = null;
        index = 0;
        issued = -1;
        ticks = 0;
        lastRepath = -REPATH_TICKS;
        lastIssue = -REISSUE_TICKS;
        lastProgress = 0;
        progressPos = null;
    }

    boolean arrived(DeathclawEntity agent, BlockPos destination, double radius) {
        var dx = destination.getX() + 0.5 - agent.getX();
        var dz = destination.getZ() + 0.5 - agent.getZ();
        return dx * dx + dz * dz <= radius * radius && Math.abs(destination.getY() - agent.getY()) <= 2.0;
    }

    void follow(DeathclawEntity agent, BlockPos destination, double speed) {
        ticks++;
        trackProgress(agent);
        var due = goal == null || goal.distSqr(destination) > REPATH_DISTANCE_SQR
            || ticks - lastRepath >= REPATH_TICKS || !path.isEmpty() && index >= path.size() - 1;
        if (session == null && due && ticks - lastRepath >= MIN_REPATH_TICKS) {
            repath(agent, destination);
        }
        if (session != null) {
            var status = session.step(CortexConfig.get().incrementalPathfindingNodeBudget);
            if (status == IncrementalPathSession.Status.DONE) {
                path = session.result();
                index = 0;
                issued = -1;
                session = null;
            } else if (status == IncrementalPathSession.Status.FAILED) {
                path = List.of();
                session = null;
            }
        }
        var navigation = agent.getNavigation();
        if (path.isEmpty()) {
            if (agent.isCrouching()) {
                steer(agent, Vec3.atBottomCenterOf(destination), speed);
            } else if (ticks - lastIssue >= REISSUE_TICKS || navigation.isDone()) {
                navigation.moveTo(destination.getX() + 0.5, destination.getY(), destination.getZ() + 0.5, speed);
                lastIssue = ticks;
            }
            return;
        }
        advance(agent, agent.isCrouching() ? CROUCHED_REACHED_SQR : REACHED_SQR);
        agent.clearObstacles(path, index);
        agent.checkHeadroom(path, index);
        if (agent.isCrouching()) {
            steer(agent, Vec3.atBottomCenterOf(path.get(index)), speed);
            issued = -1;
            return;
        }
        var aim = Math.min(index + LOOKAHEAD, path.size() - 1);
        if (aim != issued || ticks - lastIssue >= REISSUE_TICKS || navigation.isDone()) {
            var node = path.get(aim);
            navigation.moveTo(node.getX() + 0.5, node.getY(), node.getZ() + 0.5, speed);
            issued = aim;
            lastIssue = ticks;
        }
    }

    private void repath(DeathclawEntity agent, BlockPos destination) {
        goal = destination;
        lastRepath = ticks;
        session = IncrementalPathSession.of(
            agent,
            agent.blockPosition(),
            destination,
            MAX_RANGE,
            GOAL_RADIUS,
            MAX_SEARCHED,
            null,
            DeathclawTraversal.INSTANCE
        );
    }

    static void steer(DeathclawEntity agent, Vec3 point, double speed) {
        if (!agent.getNavigation().isDone()) {
            agent.getNavigation().stop();
        }
        agent.getMoveControl().setWantedPosition(point.x, point.y, point.z, speed);
    }

    private void trackProgress(DeathclawEntity agent) {
        var position = agent.position();
        if (progressPos == null || position.distanceToSqr(progressPos) > STUCK_DISTANCE_SQR) {
            progressPos = position;
            lastProgress = ticks;
            return;
        }
        if (ticks - lastProgress >= STUCK_TICKS) {
            lastProgress = ticks;
            goal = null;
            session = null;
            lastRepath = ticks - REPATH_TICKS;
            agent.getNavigation().stop();
        }
    }

    private void advance(DeathclawEntity agent, double reachedSqr) {
        while (index < path.size() - 1) {
            var current = distanceSqr(agent, path.get(index));
            if (current > reachedSqr && current < distanceSqr(agent, path.get(index + 1))) {
                return;
            }
            index++;
        }
    }

    private static double distanceSqr(DeathclawEntity agent, BlockPos node) {
        var dx = node.getX() + 0.5 - agent.getX();
        var dz = node.getZ() + 0.5 - agent.getZ();
        return dx * dx + dz * dz;
    }
}
