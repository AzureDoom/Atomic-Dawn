package mod.azure.atomicdawn.client.render.terminal;

import mod.azure.azurelib.render.item.AzItemRenderer;
import mod.azure.azurelib.render.item.AzItemRendererConfig;

public class TerminalItemRenderer extends AzItemRenderer {

    public TerminalItemRenderer() {
        super(
            AzItemRendererConfig.builder(TerminalRenderer.MODEL, TerminalRenderer.TEXTURE)
                .disableAnimationInAllContexts()
                .build()
        );
    }
}
