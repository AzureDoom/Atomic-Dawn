package mod.azure.atomicdawn.client.render.powerarmor;

import mod.azure.azurelib.model.AzBone;
import mod.azure.azurelib.model.cache.AzBakedModelCache;
import mod.azure.azurelib.render.AzRendererPipelineContext;
import mod.azure.azurelib.render.layer.AzRenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.powerarmor.PowerArmorEntity;
import mod.azure.atomicdawn.powerarmor.PowerArmorStationBlock;
import mod.azure.atomicdawn.powerarmor.PowerArmorStationBlockEntity;

public final class PowerArmorStationChainLayer implements AzRenderLayer<Long, PowerArmorStationBlockEntity> {

    private static final Identifier MODEL = AtomicDawn.id("geo/block/power_armor_station_chains.geo.json");

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
        "minecraft",
        "textures/block/iron_chain.png"
    );

    private boolean rendering;

    @Override
    public void preRender(AzRendererPipelineContext<Long, PowerArmorStationBlockEntity> context) {}

    @Override
    public void render(AzRendererPipelineContext<Long, PowerArmorStationBlockEntity> context) {
        if (rendering) {
            return;
        }
        var station = context.animatable();
        var level = station.getLevel();
        var state = station.getBlockState();
        if (level == null || !state.hasProperty(PowerArmorStationBlock.FACING)) {
            return;
        }
        var dock = PowerArmorStationBlock.dockPosition(
            station.getBlockPos(),
            state.getValue(PowerArmorStationBlock.FACING)
        );
        var nearby = new AABB(dock.x - 0.35, dock.y - 0.35, dock.z - 0.35, dock.x + 0.35, dock.y + 2.8, dock.z + 0.35);
        var occupied = level.getEntitiesOfClass(PowerArmorEntity.class, nearby)
            .stream()
            .anyMatch(armor -> armor.isDocked() && armor.position().distanceToSqr(dock) < 0.25);
        if (!occupied) {
            return;
        }
        var model = AzBakedModelCache.getInstance().getNullable(MODEL);
        if (model == null) {
            return;
        }
        var previous = context.renderType();
        var consumer = context.vertexConsumer();
        var type = RenderTypes.entityCutout(TEXTURE);
        rendering = true;
        try {
            context.setRenderType(type);
            context.setVertexConsumer(context.multiBufferSource().getBuffer(type));
            reRenderWithBakedModel(context, model);
        } finally {
            rendering = false;
            context.setRenderType(previous);
            context.setVertexConsumer(consumer);
        }
    }

    @Override
    public void renderForBone(AzRendererPipelineContext<Long, PowerArmorStationBlockEntity> context, AzBone bone) {}
}
