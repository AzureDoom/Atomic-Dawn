package mod.azure.atomicdawn.npc.wasteland;

import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.EnumSet;

public final class WastelandNpcGoals {

    private static final double PATROL_SPEED = 0.55;

    private static final double FOLLOW_SPEED = 0.7;

    private WastelandNpcGoals() {}

    private static boolean idle(WastelandNpcEntity npc) {
        return npc.isPatrolling() && !npc.hasOwner() && npc.getTarget() == null && npc.talkingPlayer() == null
            && !npc.isDowned();
    }

    public static final class PatrolGoal extends Goal {

        private static final int MIN_LEG = 20;

        private static final int MAX_LEG = 36;

        private final WastelandNpcEntity npc;

        private int pause;

        private int stuck;

        public PatrolGoal(WastelandNpcEntity npc) {
            this.npc = npc;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!idle(npc) || !npc.isPatrolLeader()) {
                return false;
            }
            if (pause > 0) {
                pause--;
                return false;
            }
            return true;
        }

        @Override
        public void start() {
            stuck = 0;
            var level = npc.level();
            var random = npc.getRandom();
            for (var attempt = 0; attempt < 6; attempt++) {
                var heading = npc.patrolHeading() + (random.nextFloat() - 0.5F) * (40F + attempt * 30F);
                var distance = MIN_LEG + random.nextInt(MAX_LEG - MIN_LEG + 1);
                var radians = heading * Mth.DEG_TO_RAD;
                var x = Mth.floor(npc.getX() - Mth.sin(radians) * distance);
                var z = Mth.floor(npc.getZ() + Mth.cos(radians) * distance);
                if (
                    level.getChunk(
                        SectionPos.blockToSectionCoord(x),
                        SectionPos.blockToSectionCoord(z),
                        ChunkStatus.FULL,
                        false
                    ) == null
                ) {
                    continue;
                }
                var y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(y - npc.getBlockY()) > 12) {
                    continue;
                }
                if (npc.getNavigation().moveTo(x + 0.5, y, z + 0.5, PATROL_SPEED)) {
                    npc.setPatrolHeading(heading);
                    return;
                }
            }
            npc.setPatrolHeading(npc.patrolHeading() + 90F + random.nextFloat() * 180F);
        }

        @Override
        public boolean canContinueToUse() {
            return idle(npc) && npc.isPatrolLeader() && !npc.getNavigation().isDone() && stuck < 100;
        }

        @Override
        public void tick() {
            if (npc.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4) {
                stuck++;
            } else {
                stuck = 0;
            }
        }

        @Override
        public void stop() {
            npc.getNavigation().stop();
            pause = 40 + npc.getRandom().nextInt(120);
        }
    }

    public static final class FollowLeaderGoal extends Goal {

        private static final double START_DISTANCE = 6.0;

        private static final double STOP_DISTANCE = 3.0;

        private static final double MAX_FOLLOW_DISTANCE = 48.0;

        private final WastelandNpcEntity npc;

        private int repath;

        public FollowLeaderGoal(WastelandNpcEntity npc) {
            this.npc = npc;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!idle(npc) || npc.patrolLeader() == null) {
                return false;
            }
            var leader = npc.leaderEntity();
            return leader != null && npc.distanceToSqr(leader) > START_DISTANCE * START_DISTANCE;
        }

        @Override
        public boolean canContinueToUse() {
            if (!idle(npc)) {
                return false;
            }
            var leader = npc.leaderEntity();
            return leader != null && npc.distanceToSqr(leader) > STOP_DISTANCE * STOP_DISTANCE;
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void stop() {
            npc.getNavigation().stop();
        }

        @Override
        public void tick() {
            var leader = npc.leaderEntity();
            if (leader == null) {
                return;
            }
            npc.getLookControl().setLookAt(leader, 10F, npc.getMaxHeadXRot());
            if (--repath > 0) {
                return;
            }
            repath = 10;
            if (npc.distanceToSqr(leader) > MAX_FOLLOW_DISTANCE * MAX_FOLLOW_DISTANCE) {
                return;
            }
            npc.getNavigation().moveTo(leader, FOLLOW_SPEED);
        }
    }
}
