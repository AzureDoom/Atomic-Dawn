package mod.azure.atomicdawn.worldgen.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.registry.ADStructureTypes;

public class LandmarkPartPiece extends StructurePiece {

    private static final Set<Identifier> WARNED = ConcurrentHashMap.newKeySet();

    private final Identifier template;

    private final BlockPos origin;

    private final Rotation rotation;

    private final boolean base;

    private final LandmarkFoundation foundation;

    public LandmarkPartPiece(
        Identifier template,
        BlockPos origin,
        Rotation rotation,
        BoundingBox box,
        boolean base,
        LandmarkFoundation foundation
    ) {
        super(ADStructureTypes.LANDMARK_PART_PIECE.get(), 0, box);
        this.template = template;
        this.origin = origin;
        this.rotation = rotation;
        this.base = base;
        this.foundation = foundation;
    }

    public LandmarkPartPiece(CompoundTag tag) {
        super(ADStructureTypes.LANDMARK_PART_PIECE.get(), tag);
        var parsed = ADRegistryUtil.tryParse(ADSerialization.getString(tag, "Template", ""));
        this.template = parsed == null ? ADRegistryUtil.vanillaId("empty") : parsed;
        this.origin = new BlockPos(
            ADSerialization.getInt(tag, "OX", 0),
            ADSerialization.getInt(tag, "OY", 0),
            ADSerialization.getInt(tag, "OZ", 0)
        );
        var rotations = Rotation.values();
        this.rotation = rotations[Math.floorMod(ADSerialization.getInt(tag, "Rotation", 0), rotations.length)];
        this.base = ADSerialization.getBoolean(tag, "Base", false);
        this.foundation = ADSerialization.read(tag, "Foundation", LandmarkFoundation.CODEC)
            .orElse(LandmarkFoundation.NONE);
    }

    @Override
    protected void addAdditionalSaveData(
        @NotNull StructurePieceSerializationContext context,
        @NotNull CompoundTag tag
    ) {
        tag.putString("Template", template.toString());
        tag.putInt("OX", origin.getX());
        tag.putInt("OY", origin.getY());
        tag.putInt("OZ", origin.getZ());
        tag.putInt("Rotation", rotation.ordinal());
        tag.putBoolean("Base", base);
        ADSerialization.store(tag, "Foundation", LandmarkFoundation.CODEC, foundation);
    }

    @Override
    public void postProcess(
        @NotNull WorldGenLevel level,
        @NotNull StructureManager structureManager,
        @NotNull ChunkGenerator generator,
        @NotNull RandomSource random,
        @NotNull BoundingBox box,
        @NotNull ChunkPos chunkPos,
        @NotNull BlockPos pivot
    ) {
        var area = LandmarkComplexStructure.intersect(box, getBoundingBox());
        if (area == null) {
            return;
        }
        var loaded = level.getLevel().getStructureTemplateManager().get(template);
        if (loaded.isEmpty()) {
            if (WARNED.add(template)) {
                AtomicDawn.LOGGER.warn("[Atomic Dawn landmarks] Missing template {}; skipping placement", template);
            }
            return;
        }
        var settings = new StructurePlaceSettings().setRotation(rotation)
            .setBoundingBox(area)
            .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
            .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
        loaded.get().placeInWorld(level, origin, origin, settings, random, Block.UPDATE_CLIENTS);
        if (base && foundation.depth() > 0) {
            foundation(level, box, area);
        }
    }

    private void foundation(WorldGenLevel level, BoundingBox box, BoundingBox area) {
        var cursor = new BlockPos.MutableBlockPos();
        var floor = origin.getY();
        var state = foundation.state();
        for (var x = area.minX(); x <= area.maxX(); x++) {
            for (var z = area.minZ(); z <= area.maxZ(); z++) {
                if (fillable(level.getBlockState(cursor.set(x, floor, z)))) {
                    continue;
                }
                for (var y = floor - 1; y >= floor - foundation.depth(); y--) {
                    cursor.set(x, y, z);
                    if (!box.isInside(cursor) || !fillable(level.getBlockState(cursor))) {
                        break;
                    }
                    level.setBlock(cursor, state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static boolean fillable(BlockState state) {
        return state.isAir() || state.canBeReplaced() || !state.getFluidState().isEmpty();
    }
}
