package mod.azure.atomicdawn.client.render.powerarmor;

import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.model.cache.AzBakedModelCache;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.layer.AzRenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.function.Function;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.powerarmor.PowerArmorPieceItem;
import mod.azure.atomicdawn.powerarmor.upgrade.PowerArmorUpgrades;

public final class PowerArmorJetpackLayer<K, T> implements AzRenderLayer<K, T> {

    private static final Identifier UPGRADE = AtomicDawn.id("jet_pack");

    private static final Identifier TEXTURE = AtomicDawn.id("textures/entity/power_armor/power_armor_jetpack.png");

    private static final Map<String, Identifier> MODELS = Map.of(
        "t45",
        model("t45"),
        "t60",
        model("t60"),
        "excavator",
        model("excavator"),
        "raider",
        model("raider"),
        "x01",
        model("x01")
    );

    private final Function<T, ItemStack> torso;

    private boolean rendering;

    public PowerArmorJetpackLayer(Function<T, ItemStack> torso) {
        this.torso = torso;
    }

    private static Identifier model(String set) {
        return AtomicDawn.id("geo/entity/power_armor_jetpack_" + set + ".geo.json");
    }

    @Override
    public void preRender(AzRendererPipelineContext<K, T> context) {}

    @Override
    public void render(AzRendererPipelineContext<K, T> context) {
        if (rendering) {
            return;
        }
        var stack = torso.apply(context.animatable());
        if (
            !(stack.getItem() instanceof PowerArmorPieceItem piece)
                || !PowerArmorUpgrades.of(stack).mods().containsValue(UPGRADE)
        ) {
            return;
        }
        var location = MODELS.get(piece.set());
        if (location == null) {
            return;
        }
        var model = AzBakedModelCache.getInstance().getNullable(location);
        if (model == null) {
            return;
        }
        var buffer = context.multiBufferSource();
        var previousType = context.renderType();
        var previousConsumer = context.vertexConsumer();
        var previousTexture = context.getTextureOverride();
        var renderType = RenderTypes.entityCutout(TEXTURE);
        rendering = true;
        try {
            context.setRenderType(renderType);
            context.setVertexConsumer(buffer.getBuffer(renderType));
            reRenderWithBakedModel(context, model);
        } finally {
            rendering = false;
            context.setRenderType(previousType);
            context.setVertexConsumer(previousConsumer);
            context.setTextureOverride(previousTexture);
        }
    }

    @Override
    public void renderForBone(AzRendererPipelineContext<K, T> context, AzBone bone) {}
}
