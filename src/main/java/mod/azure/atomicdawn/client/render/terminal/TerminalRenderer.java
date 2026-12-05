package mod.azure.atomicdawn.client.render.terminal;

import mod.azure.azurelib.render.block.AzBlockEntityRenderer;
import mod.azure.azurelib.render.block.AzBlockEntityRendererConfig;
import mod.azure.azurelib.render.layer.AzAutoGlowingLayer;
import net.minecraft.resources.Identifier;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.terminal.block.TerminalBlockEntity;

public class TerminalRenderer extends AzBlockEntityRenderer<TerminalBlockEntity> {

    public static final Identifier MODEL = AtomicDawn.id("geo/block/terminal.geo.json");

    public static final Identifier TEXTURE = AtomicDawn.id("textures/block/terminal.png");

    public TerminalRenderer() {
        super(
            AzBlockEntityRendererConfig.<TerminalBlockEntity>builder(MODEL, TEXTURE)
                .setAnimatorProvider(TerminalAnimator::new)
                .addRenderLayer(new AzAutoGlowingLayer<>())
                .build()
        );
    }
}
