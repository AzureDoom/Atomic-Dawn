package mod.azure.atomicdawn.weapon.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;

import mod.azure.atomicdawn.pipboy.light.PipBoyLightBlock;
import mod.azure.atomicdawn.registry.ADBlocks;

public final class MuzzleFlashLight {

    private MuzzleFlashLight() {}

    public static void flash(ServerLevel level, ServerPlayer shooter) {
        var muzzle = BlockPos.containing(Muzzle.position(shooter));
        var eye = BlockPos.containing(shooter.getEyePosition());

        for (var pos : new BlockPos[] { muzzle, eye }) {
            if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) {
                continue;
            }
            var state = level.getBlockState(pos);
            if (state.is(ADBlocks.PIPBOY_LIGHT.get())) {

                return;
            }
            if (!state.isAir()) {
                continue;
            }

            level.setBlock(
                pos,
                ADBlocks.PIPBOY_LIGHT.get().defaultBlockState().setValue(PipBoyLightBlock.LEVEL, 15),
                Block.UPDATE_ALL
            );
            return;
        }
    }
}
