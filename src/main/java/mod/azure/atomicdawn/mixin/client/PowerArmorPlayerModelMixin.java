package mod.azure.atomicdawn.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorRenderer;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.registry.ADItems;
import mod.azure.atomicdawn.util.MixinUtil;

@SuppressWarnings("unused")
@Mixin(PlayerModel.class)
public abstract class PowerArmorPlayerModelMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void atomicdawn$posePowerArmorRider(AvatarRenderState state, CallbackInfo ci) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null)
            return;
        var entity = minecraft.level.getEntity(state.id);
        if (!(entity instanceof Player player))
            return;
        var self = MixinUtil.<PlayerModel>self(this);
        if (
            player.getVehicle() instanceof PowerArmorEntity armor
                && minecraft.getEntityRenderDispatcher().getRenderer(armor) instanceof PowerArmorRenderer renderer
        ) {
            float partialTick = Math.clamp(state.ageInTicks - player.tickCount, 0F, 1F);
            var pose = renderer.sampleRiderPose(armor, partialTick);
            if (pose != null)
                pose.apply(self);
        }
        if (player.getMainHandItem().is(ADItems.FAT_MAN.get())) {

            boolean right = player.getMainArm() == HumanoidArm.RIGHT;
            var main = right ? self.rightArm : self.leftArm;
            var support = right ? self.leftArm : self.rightArm;
            main.setRotation((float) Math.toRadians(-105), 0F, 0F);
            support.setRotation((float) Math.toRadians(-90), right ? 0.45F : -0.45F, 0F);
        }
    }
}
