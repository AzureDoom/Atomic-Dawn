package mod.azure.atomicdawn.client.npc;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class NpcSkinRenderState extends AvatarRenderState {

    @Nullable
    public Identifier skinOverride;
}
