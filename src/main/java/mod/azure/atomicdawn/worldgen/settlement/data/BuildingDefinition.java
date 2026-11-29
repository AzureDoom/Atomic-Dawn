package mod.azure.atomicdawn.worldgen.settlement.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Optional;

import mod.azure.atomicdawn.worldgen.settlement.planning.PlanRotation;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSpecs;
import mod.azure.atomicdawn.worldgen.settlement.planning.Side;

@SuppressWarnings("OptionalUsedAsFieldOrParameterType")
public record BuildingDefinition(
    Identifier template,
    String category,
    Vec3i size,
    Entrance entrance,
    List<Integer> rotations,
    int foundationDepth,
    int clearance,
    Optional<Identifier> lootTable,
    List<Identifier> allowedDecay,
    boolean spawnMarkers,
    int maxPerSettlement,
    BlockState foundation,
    BlockState path,
    boolean workshop
) {

    public static final Codec<Side> SIDE_CODEC = Codec.STRING.comapFlatMap(name -> {
        var side = Side.byName(name);
        return side == null
            ? DataResult.error(() -> "Unknown side '" + name + "', expected north, east, south or west")
            : DataResult.success(side);
    }, Side::serializedName);

    public record Entrance(
        Side side,
        int offset
    ) {

        public static final Codec<Entrance> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                SIDE_CODEC.optionalFieldOf("side", Side.NORTH).forGetter(Entrance::side),
                Codec.intRange(0, 63).fieldOf("offset").forGetter(Entrance::offset)
            ).apply(instance, Entrance::new)
        );
    }

    public static final Codec<BuildingDefinition> CODEC = RecordCodecBuilder.<BuildingDefinition>create(
        instance -> instance.group(
            Identifier.CODEC.fieldOf("template").forGetter(BuildingDefinition::template),
            Codec.STRING.fieldOf("category").forGetter(BuildingDefinition::category),
            Vec3i.CODEC.fieldOf("size").forGetter(BuildingDefinition::size),
            Entrance.CODEC.fieldOf("entrance").forGetter(BuildingDefinition::entrance),
            Codec.INT.listOf()
                .optionalFieldOf("rotations", List.of(0, 90, 180, 270))
                .forGetter(BuildingDefinition::rotations),
            Codec.intRange(0, 16).optionalFieldOf("foundation_depth", 3).forGetter(BuildingDefinition::foundationDepth),
            Codec.intRange(0, 8).optionalFieldOf("clearance", 2).forGetter(BuildingDefinition::clearance),
            Identifier.CODEC.optionalFieldOf("loot_table").forGetter(BuildingDefinition::lootTable),
            Identifier.CODEC.listOf()
                .optionalFieldOf("allowed_decay", List.of())
                .forGetter(BuildingDefinition::allowedDecay),
            Codec.BOOL.optionalFieldOf("spawn_markers", true).forGetter(BuildingDefinition::spawnMarkers),
            Codec.intRange(0, 64)
                .optionalFieldOf("max_per_settlement", 0)
                .forGetter(BuildingDefinition::maxPerSettlement),
            BlockState.CODEC.optionalFieldOf("foundation", Blocks.COBBLESTONE.defaultBlockState())
                .forGetter(BuildingDefinition::foundation),
            BlockState.CODEC.optionalFieldOf("path", Blocks.STONE_BRICKS.defaultBlockState())
                .forGetter(BuildingDefinition::path),
            Codec.BOOL.optionalFieldOf("workshop", false).forGetter(BuildingDefinition::workshop)
        ).apply(instance, BuildingDefinition::new)
    ).validate(BuildingDefinition::validate);

    private static DataResult<BuildingDefinition> validate(BuildingDefinition definition) {
        var size = definition.size();
        if (
            size.getX() < 1 || size.getY() < 1 || size.getZ() < 1 || size.getX() > 48 || size.getY() > 48 || size
                .getZ() > 48
        ) {
            return DataResult.error(() -> "size must be three values between 1 and 48, got " + size);
        }
        if (definition.rotations().isEmpty()) {
            return DataResult.error(() -> "rotations must list at least one of 0, 90, 180, 270");
        }
        for (var rotation : definition.rotations()) {
            if (!PlanRotation.valid(rotation)) {
                return DataResult.error(() -> "rotations may only contain 0, 90, 180 or 270, got " + rotation);
            }
        }
        var side = definition.entrance().side();
        var limit = side == Side.NORTH || side == Side.SOUTH ? size.getX() : size.getZ();
        if (definition.entrance().offset() >= limit) {
            return DataResult.error(
                () -> "entrance.offset " + definition.entrance().offset() + " is outside the " + side
                    .serializedName() + " face (0-" + (limit - 1) + ")"
            );
        }
        return DataResult.success(definition);
    }

    public SettlementSpecs.BuildingSpec spec(String id) {
        return new SettlementSpecs.BuildingSpec(
            id,
            template.toString(),
            category,
            size.getX(),
            size.getY(),
            size.getZ(),
            entrance.side(),
            entrance.offset(),
            rotations,
            foundationDepth,
            clearance,
            allowedDecay.stream().map(Identifier::toString).toList(),
            spawnMarkers,
            maxPerSettlement,
            workshop
        );
    }
}
