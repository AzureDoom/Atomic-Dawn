package mod.azure.atomicdawn.registry;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.worldgen.settlement.processor.ContainerLootProcessor;
import mod.azure.atomicdawn.worldgen.settlement.processor.DecayProcessor;
import mod.azure.atomicdawn.worldgen.settlement.processor.OvergrowthProcessor;
import mod.azure.atomicdawn.worldgen.settlement.processor.RubbleProcessor;
import mod.azure.atomicdawn.worldgen.settlement.structure.CityDistrictStructure;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementBuildingPiece;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementHotspotPiece;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementInfoPiece;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementRoadPiece;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementStructure;
import mod.azure.atomicdawn.worldgen.structure.CanyonPiece;
import mod.azure.atomicdawn.worldgen.structure.CanyonStructure;
import mod.azure.atomicdawn.worldgen.structure.CraterPiece;
import mod.azure.atomicdawn.worldgen.structure.CraterStructure;
import mod.azure.atomicdawn.worldgen.structure.DryLandStructure;
import mod.azure.atomicdawn.worldgen.structure.FissurePiece;
import mod.azure.atomicdawn.worldgen.structure.FissureStructure;
import mod.azure.atomicdawn.worldgen.structure.LandmarkComplexExtension;
import mod.azure.atomicdawn.worldgen.structure.LandmarkComplexStructure;
import mod.azure.atomicdawn.worldgen.structure.LandmarkPartPiece;
import mod.azure.atomicdawn.worldgen.structure.MineCoverPiece;
import mod.azure.atomicdawn.worldgen.structure.MineStructure;
import mod.azure.atomicdawn.worldgen.structure.MountainVaultStructure;
import mod.azure.atomicdawn.worldgen.structure.PittWorksPiece;
import mod.azure.atomicdawn.worldgen.structure.PittWorksStructure;
import mod.azure.atomicdawn.worldgen.structure.RoadStructure;
import mod.azure.atomicdawn.worldgen.structure.SurfaceApproachPiece;
import mod.azure.atomicdawn.worldgen.structure.ToxicCavePiece;
import mod.azure.atomicdawn.worldgen.structure.ToxicCaveStructure;

@SuppressWarnings("unused")
public final class ADStructureTypes {

    public static final DeferredRegister<StructureType<?>> REGISTER = DeferredRegister.create(
        Registries.STRUCTURE_TYPE,
        AtomicDawn.MOD_ID
    );

    public static final DeferredHolder<StructureType<?>, StructureType<MountainVaultStructure>> MOUNTAIN_VAULT =
        REGISTER.register("mountain_vault", () -> () -> MountainVaultStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<MineStructure>> MINE = REGISTER.register(
        "mine",
        () -> () -> MineStructure.CODEC
    );

    public static final DeferredHolder<StructureType<?>, StructureType<FissureStructure>> FISSURE = REGISTER.register(
        "fissure",
        () -> () -> FissureStructure.CODEC
    );

    public static final DeferredHolder<StructureType<?>, StructureType<CraterStructure>> CRATER = REGISTER.register(
        "crater",
        () -> () -> CraterStructure.CODEC
    );

    public static final DeferredHolder<StructureType<?>, StructureType<CanyonStructure>> CANYON = REGISTER.register(
        "canyon",
        () -> () -> CanyonStructure.CODEC
    );

    public static final DeferredHolder<StructureType<?>, StructureType<DryLandStructure>> DRY_LAND = REGISTER
        .register("dry_land", () -> () -> DryLandStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<PittWorksStructure>> PITT_WORKS = REGISTER
        .register("pitt_works", () -> () -> PittWorksStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<ToxicCaveStructure>> TOXIC_CAVE = REGISTER
        .register("toxic_cave", () -> () -> ToxicCaveStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<RoadStructure>> ROAD = REGISTER.register(
        "road",
        () -> () -> RoadStructure.CODEC
    );

    public static final DeferredHolder<StructureType<?>, StructureType<SettlementStructure>> SETTLEMENT = REGISTER
        .register("settlement", () -> () -> SettlementStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<CityDistrictStructure>> CITY_DISTRICT = REGISTER
        .register("city_district", () -> () -> CityDistrictStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<LandmarkComplexStructure>> LANDMARK_COMPLEX =
        REGISTER.register("landmark_complex", () -> () -> LandmarkComplexStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<LandmarkComplexExtension>> LANDMARK_COMPLEX_EXTENSION =
        REGISTER.register(
            "landmark_complex_extension",
            () -> () -> LandmarkComplexExtension.CODEC
        );

    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(
        Registries.STRUCTURE_PIECE,
        AtomicDawn.MOD_ID
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> SURFACE_APPROACH_PIECE = PIECES.register(
        "surface_approach",
        () -> (ignored, tag) -> new SurfaceApproachPiece(tag)
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> MINE_COVER_PIECE = PIECES.register(
        "mine_cover",
        () -> (ignored, tag) -> new MineCoverPiece(tag)
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> FISSURE_PIECE = PIECES.register(
        "fissure",
        () -> (ignored, tag) -> new FissurePiece(tag)
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> CRATER_PIECE = PIECES.register(
        "crater",
        () -> (ignored, tag) -> new CraterPiece(tag)
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> CANYON_PIECE = PIECES.register(
        "canyon",
        () -> (ignored, tag) -> new CanyonPiece(tag)
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> PITT_WORKS_PIECE = PIECES.register(
        "pitt_works",
        () -> (ignored, tag) -> new PittWorksPiece(tag)
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> TOXIC_CAVE_PIECE = PIECES.register(
        "toxic_cave",
        () -> (ignored, tag) -> new ToxicCavePiece(tag)
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> SETTLEMENT_ROAD_PIECE = PIECES.register(
        "settlement_road",
        () -> (ignored, tag) -> new SettlementRoadPiece(tag)
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> SETTLEMENT_BUILDING_PIECE = PIECES
        .register("settlement_building", () -> (ignored, tag) -> new SettlementBuildingPiece(tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> SETTLEMENT_INFO_PIECE = PIECES.register(
        "settlement_info",
        () -> (ignored, tag) -> new SettlementInfoPiece(tag)
    );

    public static final DeferredHolder<StructurePieceType, StructurePieceType> SETTLEMENT_HOTSPOT_PIECE = PIECES
        .register("settlement_hotspot", () -> (ignored, tag) -> new SettlementHotspotPiece(tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> LANDMARK_PART_PIECE = PIECES.register(
        "landmark_part",
        () -> (ignored, tag) -> new LandmarkPartPiece(tag)
    );

    public static final DeferredRegister<MapCodec<? extends StructureProcessor>> PROCESSORS =
        DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, "atomicdawn");

    public static final DeferredHolder<MapCodec<? extends StructureProcessor>, MapCodec<DecayProcessor>> SETTLEMENT_DECAY =
        PROCESSORS.register("settlement_decay", () -> DecayProcessor.CODEC);

    public static final DeferredHolder<MapCodec<? extends StructureProcessor>, MapCodec<RubbleProcessor>> SETTLEMENT_RUBBLE =
        PROCESSORS.register("settlement_rubble", () -> RubbleProcessor.CODEC);

    public static final DeferredHolder<MapCodec<? extends StructureProcessor>, MapCodec<OvergrowthProcessor>> SETTLEMENT_OVERGROWTH =
        PROCESSORS.register("settlement_overgrowth", () -> OvergrowthProcessor.CODEC);

    public static final DeferredHolder<MapCodec<? extends StructureProcessor>, MapCodec<ContainerLootProcessor>> SETTLEMENT_LOOT =
        PROCESSORS.register("settlement_loot", () -> ContainerLootProcessor.CODEC);

    private ADStructureTypes() {}
}
