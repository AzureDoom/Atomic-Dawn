package mod.azure.atomicdawn.client.helper;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.neoforge.client.gui.HudLayer;
import org.jspecify.annotations.NonNull;

@FunctionalInterface
public interface ADHudLayer extends HudLayer {

    @Override
    default void render(@NonNull GuiGraphicsExtractor graphics) {
        draw(ADGuiGraphics.of(graphics), graphics.deltaTracker());
    }

    void draw(ADGuiGraphics graphics, DeltaTracker deltaTracker);
}
