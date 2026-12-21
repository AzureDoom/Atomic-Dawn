package mod.azure.atomicdawn.client.render;

import mod.azure.azurelib.render.item.AzItemRenderer;
import mod.azure.azurelib.render.item.AzItemRendererConfig;
import mod.azure.azurelib.render.item.AzItemRendererPipelineContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;

import java.util.List;

import mod.azure.atomicdawn.client.ClientWeaponState;
import mod.azure.atomicdawn.client.animation.WeaponAnimator;
import mod.azure.atomicdawn.weapon.instance.Weapons;

public class WeaponItemRenderer extends AzItemRenderer {

    private static final List<String> ANIMATED_ONLY = List.of("spent_hull", "muzzle_flash", "long_muzzle_flash");

    public WeaponItemRenderer(Identifier itemId) {
        this(
            itemId.withPath(path -> "geo/item/" + path + ".geo.json"),
            itemId.withPath(path -> "textures/item/" + path + ".png"),
            itemId.withPath(path -> "animations/item/" + path + ".animation.json")
        );
    }

    private WeaponItemRenderer(Identifier model, Identifier texture, Identifier animations) {
        super(
            AzItemRendererConfig.builder(
                ignored -> model,
                stack -> WeaponModelParts.textureOverride(stack).orElse(texture)
            )
                .setAnimatorProvider(() -> new WeaponAnimator(animations))
                .useSeparateFirstPersonAnimator()
                .disableAnimationInContexts(ItemDisplayContext.GUI, ItemDisplayContext.FIXED, ItemDisplayContext.GROUND)
                .addRenderLayer(new FirstPersonArmLayer(false))
                .addRenderLayer(new LaserMuzzleLayer())
                .addRenderLayer(new FatManHandoffLayer())
                .setPrerenderEntry(context -> {
                    WeaponModelParts.applyVisibility(
                        context.animatable(),
                        context.bakedModel()
                    );

                    if (context instanceof AzItemRendererPipelineContext aimContext) {
                        var transform = aimContext.getTransformType();
                        var blend = transform == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                            || transform == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                                ? ClientWeaponState.aimBlend()
                                : 0F;
                        if (blend > 0F) {
                            var offset = WeaponModelParts.adsOffset(context.animatable()).scale(blend / 16F);
                            context.poseStack().translate(offset.x, offset.y, offset.z);
                        }
                    }

                    if (context instanceof AzItemRendererPipelineContext staticContext) {
                        var transform = staticContext.getTransformType();
                        var still = transform == ItemDisplayContext.GUI
                            || transform == ItemDisplayContext.FIXED
                            || transform == ItemDisplayContext.GROUND;
                        for (var name : ANIMATED_ONLY) {
                            var bone = context.bakedModel().getBoneOrNull(name);
                            if (bone != null) {
                                bone.setHidden(still);
                            }
                        }
                    }

                    var loaded = context.bakedModel().getBoneOrNull("munition_loaded");
                    var action = context.bakedModel().getBoneOrNull("munition");

                    if (loaded != null && action != null) {
                        var level = Minecraft.getInstance().level;
                        var definition = level == null
                            ? null
                            : Weapons.definition(level, context.animatable());

                        loaded.setHidden(
                            definition != null
                                && Weapons.state(context.animatable(), definition).isEmpty()
                        );

                        if (context instanceof AzItemRendererPipelineContext itemContext) {
                            var transform = itemContext.getTransformType();

                            action.setHidden(
                                transform == ItemDisplayContext.GUI
                                    || transform == ItemDisplayContext.FIXED
                                    || transform == ItemDisplayContext.GROUND
                            );
                        }
                    }

                    return context;
                })
                .build()
        );
    }
}
