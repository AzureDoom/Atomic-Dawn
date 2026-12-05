package mod.azure.atomicdawn.client.render.terminal;

import mod.azure.azurelib.animation.AzAnimatorConfig;
import mod.azure.azurelib.animation.controller.AzAnimationController;
import mod.azure.azurelib.animation.controller.AzAnimationControllerContainer;
import mod.azure.azurelib.animation.impl.AzBlockAnimator;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.terminal.block.TerminalAnimations;
import mod.azure.atomicdawn.terminal.block.TerminalBlockEntity;

public class TerminalAnimator extends AzBlockAnimator<TerminalBlockEntity> {

    public static final Identifier ANIMATIONS = AtomicDawn.id("animations/block/terminal.animation.json");

    public TerminalAnimator() {
        super(AzAnimatorConfig.defaultConfig());
    }

    @Override
    public void registerControllers(AzAnimationControllerContainer<TerminalBlockEntity> container) {
        container.add(AzAnimationController.builder(this, TerminalAnimations.BASE).setTransitionLength(0).build());
    }

    @Override
    public @NotNull Identifier getAnimationLocation(TerminalBlockEntity animatable) {
        return ANIMATIONS;
    }
}
