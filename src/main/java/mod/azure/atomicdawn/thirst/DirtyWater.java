package mod.azure.atomicdawn.thirst;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;

import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.radiation.BlastZoneService;
import mod.azure.atomicdawn.radiation.IrradiatedWater;
import mod.azure.atomicdawn.worldgen.ADBiomes;

public final class DirtyWater {

    private DirtyWater() {}

    public static boolean isIrradiated(Level level, BlockPos pos, FluidState fluid) {
        return IrradiatedWater.isIrradiated(level, pos, fluid);
    }

    public static boolean isDirty(Level level, BlockPos pos, FluidState fluid) {
        if (!fluid.is(FluidTags.WATER)) {
            return false;
        }
        if (isIrradiated(level, pos, fluid) || ADWorldgenUtil.biomeIs(level, pos, ADBiomes.WASTELAND)) {
            return true;
        }
        return level instanceof ServerLevel serverLevel && BlastZoneService.inZone(serverLevel, pos);
    }
}
