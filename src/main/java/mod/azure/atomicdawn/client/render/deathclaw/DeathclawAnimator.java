package mod.azure.atomicdawn.client.render.deathclaw;

import mod.azure.azurelib.animation.AzAnimatorConfig;
import mod.azure.azurelib.animation.controller.AzAnimationController;
import mod.azure.azurelib.animation.controller.AzAnimationControllerContainer;
import mod.azure.azurelib.animation.impl.AzEntityAnimator;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawAnimations;
import mod.azure.atomicdawn.entity.deathclaw.DeathclawEntity;

public class DeathclawAnimator extends AzEntityAnimator<DeathclawEntity> {

    public static final Identifier ANIMATIONS = AtomicDawn.id("animations/entity/deathclaw.animation.json");

    public DeathclawAnimator() {
        super(AzAnimatorConfig.defaultConfig());
    }

    @Override
    public void registerControllers(AzAnimationControllerContainer<DeathclawEntity> container) {
        container.add(AzAnimationController.builder(this, DeathclawAnimations.BASE).setTransitionLength(4).build());
        container.add(AzAnimationController.builder(this, DeathclawAnimations.ACTION).setTransitionLength(2).build());
    }

    @Override
    public @NotNull Identifier getAnimationLocation(DeathclawEntity animatable) {
        return ANIMATIONS;
    }
}
