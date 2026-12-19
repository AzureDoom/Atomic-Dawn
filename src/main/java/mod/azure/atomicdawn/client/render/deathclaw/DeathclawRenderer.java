package mod.azure.atomicdawn.client.render.deathclaw;

import mod.azure.azurelib.hitbox.AzHitboxes;
import mod.azure.azurelib.render.entity.AzEntityRenderer;
import mod.azure.azurelib.render.entity.AzEntityRendererConfig;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.NonNull;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

public class DeathclawRenderer extends AzEntityRenderer<DeathclawEntity> {

    private static final Identifier MODEL = AtomicDawn.id("geo/entity/deathclaw.geo.json");

    private static final Identifier TEXTURE = AtomicDawn.id("textures/entity/deathclaw/deathclaw.png");

    public DeathclawRenderer(EntityRendererProvider.Context context) {
        super(
            AzEntityRendererConfig.builder(DeathclawRenderer::model, DeathclawRenderer::texture)
                .setAnimatorProvider(DeathclawAnimator::new)
                .setDeathMaxRotation(0F)
                .setShadowRadius(1.0F)
                .build(),
            context
        );
    }

    private static Identifier model(DeathclawEntity entity) {
        return MODEL;
    }

    private static Identifier texture(DeathclawEntity entity) {
        return TEXTURE;
    }

    @Override
    protected @NonNull AABB getBoundingBoxForCulling(@NonNull DeathclawEntity entity, float partialTicks) {
        return AzHitboxes.getCullingBox(entity, super.getBoundingBoxForCulling(entity, partialTicks));
    }
}
