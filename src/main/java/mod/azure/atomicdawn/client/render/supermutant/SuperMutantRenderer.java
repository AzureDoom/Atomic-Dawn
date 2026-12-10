package mod.azure.atomicdawn.client.render.supermutant;

import mod.azure.azurelib.hitbox.AzHitboxes;
import mod.azure.azurelib.render.entity.AzEntityRenderer;
import mod.azure.azurelib.render.entity.AzEntityRendererConfig;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.NonNull;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.entity.supermutant.SuperMutantEntity;

public class SuperMutantRenderer extends AzEntityRenderer<SuperMutantEntity> {

    public SuperMutantRenderer(EntityRendererProvider.Context context) {
        super(
            AzEntityRendererConfig.builder(SuperMutantRenderer::model, SuperMutantRenderer::texture)
                .setAnimatorProvider(SuperMutantAnimator::new)
                .addRenderLayer(new SuperMutantItemLayer())
                .setPrerenderEntry(render -> {
                    var model = render.bakedModel();
                    var bone = model == null ? null : model.getBoneOrNull("suicider_nuke");
                    if (bone != null) {
                        bone.setHidden(render.animatable().detonated());
                    }
                    return render;
                })
                .setDeathMaxRotation(0F)
                .setShadowRadius(0.9F)
                .build(),
            context
        );
    }

    private static Identifier model(SuperMutantEntity mutant) {
        return mutant.isSuicider()
            ? AtomicDawn.id("geo/entity/" + mutant.variant().serializedName() + "_suicider.geo.json")
            : mutant.variant().model();
    }

    private static Identifier texture(SuperMutantEntity mutant) {
        return mutant.isSuicider()
            ? AtomicDawn.id("textures/entity/super_mutant/" + mutant.variant().serializedName() + "_suicider.png")
            : mutant.variant().texture();
    }

    @Override
    protected @NonNull AABB getBoundingBoxForCulling(@NonNull SuperMutantEntity entity, float partialTicks) {
        return AzHitboxes.getCullingBox(entity, super.getBoundingBoxForCulling(entity, partialTicks));
    }
}
