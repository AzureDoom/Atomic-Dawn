package mod.azure.atomicdawn.entity.deathclaw.ai;

import com.azure.azurecortex.api.navigation.MovementCapability;
import com.azure.azurecortex.navigation.astar.AStarPathfinder;
import com.azure.azurecortex.navigation.traversal.TraversalContext;
import com.azure.azurecortex.navigation.traversal.TraversalEvaluator;
import com.azure.azurecortex.navigation.traversal.TraversalQueries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

final class DeathclawTraversal implements TraversalEvaluator {

    static final DeathclawTraversal INSTANCE = new DeathclawTraversal();

    private static final double IMPASSABLE = 9999.0;

    private static final double TIGHT_PENALTY = 1.5;

    private static final int MAX_DROP = 3;

    private DeathclawTraversal() {}

    @Override
    public List<BlockPos> neighbors(TraversalContext context, BlockPos pos, BlockPos goal) {
        var level = context.level();
        var mob = context.mob();
        var result = new ArrayList<BlockPos>();
        for (var direction : Direction.Plane.HORIZONTAL) {
            var base = pos.relative(direction);
            add(level, mob, result, base);
            add(level, mob, result, base.above());
            for (var drop = 1; drop <= MAX_DROP; drop++) {
                add(level, mob, result, base.below(drop));
            }
        }
        return result;
    }

    private static void add(Level level, Mob mob, List<BlockPos> result, BlockPos feet) {
        if (fitsCrouched(level, mob, feet)) {
            result.add(feet);
        }
    }

    static boolean fitsCrouched(Level level, Mob mob, BlockPos feet) {
        var head = feet.above();
        if (!TraversalQueries.isSafeBlock(level, feet, mob) || !TraversalQueries.isSafeBlock(level, head, mob)) {
            return false;
        }
        var capability = MovementCapability.of(mob);
        if (!clear(level, capability, feet) || !clear(level, capability, head)) {
            return false;
        }
        var below = feet.below();
        return !level.getFluidState(feet).isEmpty() || !level.getBlockState(below)
            .getCollisionShape(level, below)
            .isEmpty();
    }

    private static boolean clear(Level level, MovementCapability capability, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() || capability.isPassableSolid(level, pos, state);
    }

    @Override
    public double cost(TraversalContext context, BlockPos from, BlockPos to) {
        var cost = AStarPathfinder.INSTANCE.cost(context, from, to);
        if (cost >= IMPASSABLE) {
            return cost;
        }
        var level = context.level();
        var mob = context.mob();
        if (level.getFluidState(to).is(FluidTags.WATER) || level.getFluidState(to.below()).is(FluidTags.WATER)) {
            cost += AtomicDawn.CONFIG.server.entities.creatures.deathclaws.behavior.WATER_PATH_PENALTY;
        }
        if (mob instanceof DeathclawEntity claw && !claw.isCrouching() && !AStarPathfinder.canStandAt(level, mob, to)) {
            cost += TIGHT_PENALTY;
        }
        return cost;
    }

    @Override
    public double heuristic(BlockPos a, BlockPos b) {
        return AStarPathfinder.INSTANCE.heuristic(a, b);
    }

    @Override
    public BlockPos normalizeFeet(BlockPos pos) {
        return AStarPathfinder.INSTANCE.normalizeFeet(pos);
    }
}
