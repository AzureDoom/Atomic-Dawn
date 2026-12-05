package mod.azure.atomicdawn.weapon.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import mod.azure.atomicdawn.pipboy.light.PipBoyLightBlock;
import mod.azure.atomicdawn.registry.ADBlocks;

final class LaserBeamLight {

    private static final int MAX_INTERVALS = 64;

    private LaserBeamLight() {}

    static void flash(ServerLevel level, Vec3 start, Vec3 end) {
        int intervals = Math.clamp((int) Math.ceil(start.distanceTo(end) / 2.0), 1, MAX_INTERVALS);
        var light = ADBlocks.PIPBOY_LIGHT.get().defaultBlockState().setValue(PipBoyLightBlock.LEVEL, 15);
        for (int i = 0; i <= intervals; i++) {

            var pos = BlockPos.containing(start.lerp(end, (double) i / intervals * 0.999));
            if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) {
                continue;
            }
            if (level.getBlockState(pos).isAir()) {
                level.setBlock(pos, light, Block.UPDATE_ALL);
            }
        }
    }
}
