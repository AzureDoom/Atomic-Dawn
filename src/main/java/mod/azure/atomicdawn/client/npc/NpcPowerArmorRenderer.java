package mod.azure.atomicdawn.client.npc;

import mod.azure.azurelib.render.entity.AzEntityRenderer;
import mod.azure.azurelib.render.entity.AzEntityRendererConfig;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorModelParts;
import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorRenderer;
import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorSetLayer;
import mod.azure.atomicdawn.client.render.powerarmor.PowerArmorTextures;
import mod.azure.atomicdawn.npc.NpcEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorPaint;
import mod.azure.atomicdawn.powerarmor.PowerArmorSlot;

public class NpcPowerArmorRenderer extends AzEntityRenderer<NpcEntity> {

    private static final int[] UNPAINTED = PowerArmorPaint.colors(
        new ItemStack[PowerArmorSlot.COUNT],
        PowerArmorPaint.NONE
    );

    public NpcPowerArmorRenderer(EntityRendererProvider.Context context) {
        super(
            AzEntityRendererConfig.<NpcEntity>builder(
                ignored -> PowerArmorRenderer.MODEL,
                ignored -> PowerArmorTextures.TEXTURE
            )
                .setAnimatorProvider(NpcPowerArmorAnimator::new)
                .setPrerenderEntry(render -> {
                    var installed = new String[PowerArmorSlot.COUNT];
                    Arrays.fill(installed, render.animatable().powerArmor());
                    PowerArmorModelParts.applyItem(render.bakedModel(), installed, true);
                    return render;
                })
                .addRenderLayer(
                    new PowerArmorSetLayer<UUID, NpcEntity>(
                        npc -> npc.hasPowerArmor() ? List.of(npc.powerArmor()) : List.<String>of(),
                        ignored -> UNPAINTED
                    )
                )
                .addRenderLayer(new NpcPowerArmorItemLayer())
                .build(),
            context
        );
    }

    @Override
    protected boolean shouldShowName(@NotNull NpcEntity entity, double distanceToCameraSq) {
        return false;
    }
}
