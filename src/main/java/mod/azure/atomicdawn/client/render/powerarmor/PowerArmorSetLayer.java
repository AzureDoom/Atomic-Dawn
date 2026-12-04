package mod.azure.atomicdawn.client.render.powerarmor;

import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.model.cache.AzBakedModelCache;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.layer.AzRenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;

import java.util.Collection;
import java.util.function.Function;

public final class PowerArmorSetLayer<K, T> implements AzRenderLayer<K, T> {

    private final Function<T, Collection<String>> sets;

    private final Function<T, int[]> colors;

    private boolean rendering;

    public PowerArmorSetLayer(Function<T, Collection<String>> sets, Function<T, int[]> colors) {
        this.sets = sets;
        this.colors = colors;
    }

    @Override
    public void preRender(AzRendererPipelineContext<K, T> context) {}

    @Override
    public void render(AzRendererPipelineContext<K, T> context) {
        if (rendering) {
            return;
        }
        var animatable = context.animatable();
        var installed = sets.apply(animatable);
        if (installed.isEmpty()) {
            return;
        }
        var paint = colors.apply(animatable);
        var bufferSource = context.multiBufferSource();
        var previous = context.renderType();
        rendering = true;
        try {
            for (var set : installed) {
                var sheet = PowerArmorTextures.sheet(set);
                var model = AzBakedModelCache.getInstance().getNullable(sheet.model());
                if (model == null) {
                    continue;
                }
                var renderType = RenderTypes.entityCutout(PowerArmorTextures.texture(sheet, paint));
                context.setRenderType(renderType);
                context.setVertexConsumer(bufferSource.getBuffer(renderType));
                reRenderWithBakedModel(context, model);
            }
        } finally {
            rendering = false;
            context.setRenderType(previous);
            context.setVertexConsumer(bufferSource.getBuffer(previous));
        }
    }

    @Override
    public void renderForBone(AzRendererPipelineContext<K, T> context, AzBone bone) {}
}
