package mod.azure.atomicdawn.worldgen.settlement.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.registry.ADStructureTypes;
import mod.azure.atomicdawn.worldgen.settlement.data.BuildingDefinition;
import mod.azure.atomicdawn.worldgen.settlement.data.DecayProfile;
import mod.azure.atomicdawn.worldgen.settlement.planning.Bounds;
import mod.azure.atomicdawn.worldgen.settlement.planning.BuildingPlan;
import mod.azure.atomicdawn.worldgen.settlement.planning.PlanRotation;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSeed;
import mod.azure.atomicdawn.worldgen.settlement.planning.Side;
import mod.azure.atomicdawn.worldgen.settlement.processor.ContainerLootProcessor;
import mod.azure.atomicdawn.worldgen.settlement.processor.DecayProcessor;
import mod.azure.atomicdawn.worldgen.settlement.processor.OvergrowthProcessor;
import mod.azure.atomicdawn.worldgen.settlement.processor.RubbleProcessor;
import mod.azure.atomicdawn.worldgen.settlement.processor.SettlementProcessorSettings;

@SuppressWarnings("OptionalUsedAsFieldOrParameterType")
public class SettlementBuildingPiece extends StructurePiece {

    private static final int PATH_CLEARANCE = 3;

    private static final int PATH_FILL = 3;

    private final String buildingId;

    private final String category;

    private final Identifier template;

    private final int rotation;

    private final BlockPos origin;

    private final Bounds footprint;

    private final int sizeX;

    private final int sizeY;

    private final int sizeZ;

    private final Side facing;

    private final int entranceX;

    private final int entranceZ;

    private final int pathLength;

    private final int foundationDepth;

    private final BlockState foundation;

    private final BlockState path;

    private final Optional<Identifier> lootTable;

    private final String decayId;

    private final DecayProfile decay;

    private final long seed;

    public SettlementBuildingPiece(BuildingPlan plan, BuildingDefinition definition, DecayProfile decay) {
        super(ADStructureTypes.SETTLEMENT_BUILDING_PIECE.get(), 1, box(plan.reserved(), plan.y(), plan.sizeY()));
        this.buildingId = plan.buildingId();
        this.category = plan.category();
        this.template = definition.template();
        this.rotation = plan.rotation();
        this.origin = new BlockPos(plan.x(), plan.y(), plan.z());
        this.footprint = plan.bounds();
        this.sizeX = plan.sizeX();
        this.sizeY = plan.sizeY();
        this.sizeZ = plan.sizeZ();
        this.facing = plan.facing();
        this.entranceX = plan.entranceX();
        this.entranceZ = plan.entranceZ();
        this.pathLength = plan.pathLength();
        this.foundationDepth = plan.foundationDepth();
        this.foundation = definition.foundation();
        this.path = definition.path();
        this.lootTable = definition.lootTable();
        this.decayId = plan.decayId();
        this.decay = decay;
        this.seed = plan.seed();
    }

    public SettlementBuildingPiece(CompoundTag tag) {
        super(ADStructureTypes.SETTLEMENT_BUILDING_PIECE.get(), tag);
        this.buildingId = ADSerialization.getString(tag, "Building", "");
        this.category = ADSerialization.getString(tag, "Category", "");
        var parsed = ADRegistryUtil.tryParse(ADSerialization.getString(tag, "Template", ""));
        this.template = parsed == null ? ADRegistryUtil.vanillaId("empty") : parsed;
        this.rotation = ADSerialization.getInt(tag, "Rotation", 0);
        this.origin = new BlockPos(
            ADSerialization.getInt(tag, "OX", 0),
            ADSerialization.getInt(tag, "OY", 0),
            ADSerialization.getInt(tag, "OZ", 0)
        );
        this.footprint = SettlementPieceData.getBounds(tag, "Foot");
        this.sizeX = ADSerialization.getInt(tag, "SX", 1);
        this.sizeY = ADSerialization.getInt(tag, "SY", 1);
        this.sizeZ = ADSerialization.getInt(tag, "SZ", 1);
        var side = Side.byName(ADSerialization.getString(tag, "Facing", "south"));
        this.facing = side == null ? Side.SOUTH : side;
        this.entranceX = ADSerialization.getInt(tag, "EX", origin.getX());
        this.entranceZ = ADSerialization.getInt(tag, "EZ", origin.getZ());
        this.pathLength = ADSerialization.getInt(tag, "Path", 0);
        this.foundationDepth = ADSerialization.getInt(tag, "FoundationDepth", 3);
        this.foundation = ADSerialization.read(tag, "Foundation", BlockState.CODEC)
            .orElse(Blocks.COBBLESTONE.defaultBlockState());
        this.path = ADSerialization.read(tag, "PathBlock", BlockState.CODEC)
            .orElse(Blocks.STONE_BRICKS.defaultBlockState());
        this.lootTable = ADSerialization.read(tag, "LootTable", Identifier.CODEC);
        this.decayId = ADSerialization.getString(tag, "Decay", "");
        this.decay = ADSerialization.read(tag, "DecayProfile", DecayProfile.CODEC).orElse(DecayProfile.NONE);
        this.seed = ADSerialization.getLong(tag, "Seed", 0L);
    }

    private static BoundingBox box(Bounds bounds, int floorY, int height) {
        return new BoundingBox(
            bounds.minX(),
            floorY,
            bounds.minZ(),
            bounds.maxX(),
            floorY + Math.max(1, height) - 1,
            bounds.maxZ()
        );
    }

    public String buildingId() {
        return buildingId;
    }

    public String category() {
        return category;
    }

    public String decayId() {
        return decayId;
    }

    @Override
    protected void addAdditionalSaveData(
        @NotNull StructurePieceSerializationContext context,
        @NotNull CompoundTag tag
    ) {
        tag.putInt("Version", SettlementPieceData.PIECE_VERSION);
        tag.putString("Building", buildingId);
        tag.putString("Category", category);
        tag.putString("Template", template.toString());
        tag.putInt("Rotation", rotation);
        tag.putInt("OX", origin.getX());
        tag.putInt("OY", origin.getY());
        tag.putInt("OZ", origin.getZ());
        SettlementPieceData.putBounds(tag, "Foot", footprint);
        tag.putInt("SX", sizeX);
        tag.putInt("SY", sizeY);
        tag.putInt("SZ", sizeZ);
        tag.putString("Facing", facing.serializedName());
        tag.putInt("EX", entranceX);
        tag.putInt("EZ", entranceZ);
        tag.putInt("Path", pathLength);
        tag.putInt("FoundationDepth", foundationDepth);
        ADSerialization.store(tag, "Foundation", BlockState.CODEC, foundation);
        ADSerialization.store(tag, "PathBlock", BlockState.CODEC, path);
        lootTable.ifPresent(id -> tag.putString("LootTable", id.toString()));
        tag.putString("Decay", decayId);
        ADSerialization.store(tag, "DecayProfile", DecayProfile.CODEC, decay);
        tag.putLong("Seed", seed);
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
        var templates = level.getLevel().getStructureTemplateManager();
        var loaded = templates.get(template);
        if (loaded.isEmpty()) {
            SettlementPieceData.warnOnce(
                "template:" + template,
                "Missing template {} for settlement building {}; skipping placement",
                template,
                buildingId
            );
            return;
        }
        var cursor = new BlockPos.MutableBlockPos();
        foundation(level, box, cursor);
        var settings = new StructurePlaceSettings().setRotation(SettlementPieceData.rotation(rotation))
            .setBoundingBox(box)
            .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        if (!decay.isEmpty()) {
            var local = localEntrance();
            var processorSettings = new SettlementProcessorSettings(seed, decay, sizeY, local[0], local[1]);
            settings.addProcessor(new DecayProcessor(processorSettings));
            settings.addProcessor(new RubbleProcessor(processorSettings));
            settings.addProcessor(new OvergrowthProcessor(processorSettings));
        }
        settings.addProcessor(new ContainerLootProcessor(seed, lootTable));
        var placement = RandomSource.create(
            SettlementSeed.hash(seed, chunkPos.getMinBlockX(), 0, chunkPos.getMinBlockZ(), 60)
        );
        loaded.get().placeInWorld(level, origin, origin, settings, placement, Block.UPDATE_CLIENTS);
        path(level, box, cursor);
    }

    private void foundation(WorldGenLevel level, BoundingBox box, BlockPos.MutableBlockPos cursor) {
        var minX = Math.max(box.minX(), footprint.minX());
        var maxX = Math.min(box.maxX(), footprint.maxX());
        var minZ = Math.max(box.minZ(), footprint.minZ());
        var maxZ = Math.min(box.maxZ(), footprint.maxZ());
        var floor = origin.getY();
        for (var x = minX; x <= maxX; x++) {
            for (var z = minZ; z <= maxZ; z++) {
                for (var y = floor - 1; y >= floor - foundationDepth; y--) {
                    if (!SettlementPieceData.fillable(level.getBlockState(cursor.set(x, y, z)))) {
                        break;
                    }
                    SettlementPieceData.set(level, box, cursor, foundation);
                }
            }
        }
    }

    private void path(WorldGenLevel level, BoundingBox box, BlockPos.MutableBlockPos cursor) {
        var floor = origin.getY();
        for (var step = 1; step <= pathLength; step++) {
            var x = entranceX + facing.dx() * step;
            var z = entranceZ + facing.dz() * step;
            if (x < box.minX() || x > box.maxX() || z < box.minZ() || z > box.maxZ()) {
                continue;
            }
            for (var y = floor + 1; y <= floor + PATH_CLEARANCE; y++) {
                var state = level.getBlockState(cursor.set(x, y, z));
                if (!state.isAir() && !state.hasBlockEntity()) {
                    SettlementPieceData.set(level, box, cursor, Blocks.AIR.defaultBlockState());
                }
            }
            SettlementPieceData.set(level, box, cursor.set(x, floor, z), path);
            for (var y = floor - 1; y >= floor - PATH_FILL; y--) {
                if (!SettlementPieceData.fillable(level.getBlockState(cursor.set(x, y, z)))) {
                    break;
                }
                SettlementPieceData.set(level, box, cursor, foundation);
            }
        }
    }

    private int[] localEntrance() {
        return PlanRotation.rotate(
            entranceX - origin.getX(),
            entranceZ - origin.getZ(),
            360 - Math.floorMod(rotation, 360)
        );
    }
}
