package mod.azure.atomicdawn.mixin;

import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import mod.azure.atomicdawn.legendary.LegendaryService;

@SuppressWarnings("unused")
@Mixin(Mob.class)
public abstract class MobLegendarySpawnMixin {

    @Inject(method = "finalizeSpawn", at = @At("RETURN"))
    private void atomicdawn$rollLegendary(
        ServerLevelAccessor level,
        DifficultyInstance difficulty,
        EntitySpawnReason spawnReason,
        @Nullable SpawnGroupData groupData,
        CallbackInfoReturnable<SpawnGroupData> cir
    ) {
        LegendaryService.onFinalizeSpawn((Mob) (Object) this, level, spawnReason);
    }
}
