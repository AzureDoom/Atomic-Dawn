package mod.azure.atomicdawn.worldgen.settlement.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.registry.ADStructureTypes;
import mod.azure.atomicdawn.worldgen.settlement.planning.Bounds;
import mod.azure.atomicdawn.worldgen.settlement.planning.MarkerPlan;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementNames;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementPlan;

public class SettlementInfoPiece extends StructurePiece {

    public static final Codec<MarkerPlan> MARKER_CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(MarkerPlan::id),
            Codec.STRING.xmap(MarkerPlan.Kind::byName, MarkerPlan.Kind::serializedName)
                .fieldOf("kind")
                .forGetter(MarkerPlan::kind),
            Codec.INT.fieldOf("x").forGetter(MarkerPlan::x),
            Codec.INT.fieldOf("y").forGetter(MarkerPlan::y),
            Codec.INT.fieldOf("z").forGetter(MarkerPlan::z),
            Codec.STRING.optionalFieldOf("entity", "").forGetter(MarkerPlan::entity),
            Codec.INT.optionalFieldOf("count", 0).forGetter(MarkerPlan::count),
            Codec.INT.optionalFieldOf("building", -1).forGetter(MarkerPlan::building)
        ).apply(instance, MarkerPlan::new)
    );

    private final String settlementId;

    private final String name;

    private final String typeId;

    private final String styleId;

    private final String occupationId;

    private final long seed;

    private final long planHash;

    private final int generationVersion;

    private final Bounds area;

    private final BlockPos center;

    private final int maxActive;

    private final int buildingCount;

    private final List<MarkerPlan> markers;

    public SettlementInfoPiece(SettlementPlan plan, int maxActive) {
        super(
            ADStructureTypes.SETTLEMENT_INFO_PIECE.get(),
            0,
            new BoundingBox(
                plan.centerX(),
                plan.centerY(),
                plan.centerZ(),
                plan.centerX(),
                plan.centerY(),
                plan.centerZ()
            )
        );
        this.settlementId = plan.id();
        this.name = plan.name();
        this.typeId = plan.typeId();
        this.styleId = plan.styleId();
        this.occupationId = plan.occupationId();
        this.seed = plan.seed();
        this.planHash = plan.hash();
        this.generationVersion = plan.generationVersion();
        this.area = plan.bounds();
        this.center = new BlockPos(plan.centerX(), plan.centerY(), plan.centerZ());
        this.maxActive = maxActive;
        this.buildingCount = plan.buildings().size();
        this.markers = plan.markers();
    }

    public SettlementInfoPiece(CompoundTag tag) {
        super(ADStructureTypes.SETTLEMENT_INFO_PIECE.get(), tag);
        this.settlementId = ADSerialization.getString(tag, "Settlement", "");
        this.typeId = ADSerialization.getString(tag, "Type", "");
        this.styleId = ADSerialization.getString(tag, "Style", "");
        this.occupationId = ADSerialization.getString(tag, "Occupation", "");
        this.seed = ADSerialization.getLong(tag, "Seed", 0L);
        this.planHash = ADSerialization.getLong(tag, "PlanHash", 0L);
        this.generationVersion = ADSerialization.getInt(tag, "GenerationVersion", 0);
        this.area = SettlementPieceData.getBounds(tag, "Area");
        this.center = new BlockPos(
            ADSerialization.getInt(tag, "CX", 0),
            ADSerialization.getInt(tag, "CY", 0),
            ADSerialization.getInt(tag, "CZ", 0)
        );
        this.maxActive = ADSerialization.getInt(tag, "MaxActive", 8);
        this.buildingCount = ADSerialization.getInt(tag, "Buildings", 0);
        this.markers = ADSerialization.read(tag, "Markers", MARKER_CODEC.listOf()).orElse(List.of());
        var stored = ADSerialization.getString(tag, "Name", "");
        this.name = stored.isEmpty() ? SettlementNames.generate(seed) : stored;
    }

    @Override
    protected void addAdditionalSaveData(
        @NotNull StructurePieceSerializationContext context,
        @NotNull CompoundTag tag
    ) {
        tag.putInt("Version", SettlementPieceData.PIECE_VERSION);
        tag.putString("Settlement", settlementId);
        tag.putString("Name", name);
        tag.putString("Type", typeId);
        tag.putString("Style", styleId);
        tag.putString("Occupation", occupationId);
        tag.putLong("Seed", seed);
        tag.putLong("PlanHash", planHash);
        tag.putInt("GenerationVersion", generationVersion);
        SettlementPieceData.putBounds(tag, "Area", area);
        tag.putInt("CX", center.getX());
        tag.putInt("CY", center.getY());
        tag.putInt("CZ", center.getZ());
        tag.putInt("MaxActive", maxActive);
        tag.putInt("Buildings", buildingCount);
        ADSerialization.store(tag, "Markers", MARKER_CODEC.listOf(), markers);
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
    ) {}

    public String settlementId() {
        return settlementId;
    }

    public String name() {
        return name;
    }

    public List<MarkerPlan> markers(MarkerPlan.Kind kind) {
        return markers.stream().filter(marker -> marker.kind() == kind).toList();
    }

    public String typeId() {
        return typeId;
    }

    public String styleId() {
        return styleId;
    }

    public String occupationId() {
        return occupationId;
    }

    public long planHash() {
        return planHash;
    }

    public int generationVersion() {
        return generationVersion;
    }

    public Bounds area() {
        return area;
    }

    public BlockPos center() {
        return center;
    }

    public int maxActive() {
        return maxActive;
    }

    public int buildingCount() {
        return buildingCount;
    }

    public List<MarkerPlan> markers() {
        return markers;
    }
}
