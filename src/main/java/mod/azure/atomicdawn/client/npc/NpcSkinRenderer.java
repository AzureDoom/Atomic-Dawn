package mod.azure.atomicdawn.client.npc;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

@SuppressWarnings("rawtypes")
public class NpcSkinRenderer extends AvatarRenderer {

    public NpcSkinRenderer(EntityRendererProvider.Context context, boolean slim) {
        super(context, slim);
    }

    @Override
    public @NotNull AvatarRenderState createRenderState() {
        return new NpcSkinRenderState();
    }

    @Override
    public @NotNull Identifier getTextureLocation(@NotNull AvatarRenderState state) {
        if (state instanceof NpcSkinRenderState skin && skin.skinOverride != null) {
            return skin.skinOverride;
        }
        return super.getTextureLocation(state);
    }
}
