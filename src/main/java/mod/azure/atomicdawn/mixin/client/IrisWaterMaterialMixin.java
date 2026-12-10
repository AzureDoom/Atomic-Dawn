package mod.azure.atomicdawn.mixin.client;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import mod.azure.atomicdawn.registry.ADBlocks;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.materialmap.BlockMaterialMapping", remap = false)
public abstract class IrisWaterMaterialMixin {

    @Inject(method = "createBlockStateIdMap", at = @At("RETURN"), remap = false)
    private static void atomicdawn$aliasWater(CallbackInfoReturnable<Object2IntMap<BlockState>> cir) {
        var ids = cir.getReturnValue();
        var water = Blocks.WATER.defaultBlockState();
        if (!ids.containsKey(water)) {
            return;
        }
        var id = ids.getInt(water);
        for (var state : ADBlocks.IRRADIATED_WATER.get().getStateDefinition().getPossibleStates()) {
            ids.putIfAbsent(state, id);
        }
    }
}
