package mod.azure.atomicdawn.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import mod.azure.atomicdawn.client.effect.RgbShader;

@Mixin(ShaderManager.class)
public abstract class RgbShaderManagerMixin {

    @ModifyExpressionValue(
        method = "loadShader", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;"
        )
    )
    private static String atomicdawn$patchShader(
        String source,
        @Local(argsOnly = true, name = "location") Identifier id
    ) {
        return RgbShader.patch(id.toString(), source);
    }
}
